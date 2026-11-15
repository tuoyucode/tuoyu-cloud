package org.tuoyu.workflow.rule;

import org.dromara.warm.flow.core.exception.FlowException;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.expression.AccessException;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.EvaluationException;
import org.springframework.expression.Expression;
import org.springframework.expression.MethodExecutor;
import org.springframework.expression.ParseException;
import org.springframework.expression.ParserContext;
import org.springframework.expression.common.TemplateParserContext;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.DataBindingMethodResolver;
import org.springframework.expression.spel.support.MapAccessor;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;
import org.tuoyu.workflow.common.ConditionalOnEnable;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 流程表达式的求值器：流程定义中的办理人（{@code #{…}}）、条件（{@code spel@@…}、{@code default@@…}）、
 * 监听器（{@code #{…}}）、票签（{@code spel@@…}、{@code default@@…}）都经由本类求值。
 * <p>
 * 表达式只能使用传入的流程变量，只能引用白名单中的 Bean 并调用其自身的公开方法；
 * 不能引用其他 Bean、不能引用类型、不能调用构造器、不能调用变量上的方法或反射相关的方法。
 * 流程定义由设计者编写，但可能来自导入的 JSON，求值范围收窄后即使导入恶意定义也无法访问容器中的其他组件
 *
 * @author tuoyu
 */
@ConditionalOnEnable
@Component
public class FlowExpressionEvaluator {

    /**
     * 表达式中允许通过 {@code @名称} 引用的 Bean，白名单之外的名称一律拒绝
     */
    private static final Set<String> BEAN_WHITELIST = Set.of("spelRuleComponent");

    /**
     * 模板表达式（#{…}）的解析上下文
     */
    private static final ParserContext PARSER_CONTEXT = new TemplateParserContext();

    private final ListableBeanFactory beanFactory;

    private final SpelExpressionParser parser = new SpelExpressionParser();

    /**
     * 已解析的表达式（流程定义中的表达式数量有限，重复求值直接复用）
     */
    private final Map<String, Expression> parsedExpressions = new ConcurrentHashMap<>();

    /**
     * 在白名单 Bean 实例上解析实例方法（不含 Object 声明的方法）
     */
    private final DataBindingMethodResolver instanceMethodResolver = DataBindingMethodResolver.forInstanceMethodInvocation();

    public FlowExpressionEvaluator(ListableBeanFactory beanFactory) {
        this.beanFactory = beanFactory;
    }

    /**
     * 求值模板表达式
     *
     * @param expression 模板表达式，形如 #{@…}
     * @param variables  流程变量，经 {@code #名称} 引用，为 null 时按空变量
     * @return 表达式的值
     * @throws FlowException 表达式违反求值范围或解析、求值失败时
     */
    public Object evaluate(String expression, Map<String, Object> variables) {
        try {
            Expression parsed = parsedExpressions.computeIfAbsent(expression,
                value -> parser.parseExpression(value, PARSER_CONTEXT));
            return parsed.getValue(buildContext(variables));
        } catch (ParseException | EvaluationException e) {
            throw new FlowException("流程表达式不允许或执行失败：" + expression, e);
        }
    }

    /**
     * 每次求值新建求值上下文：按白名单配置 Bean 引用、方法调用、属性读取，类型引用与构造器一律拒绝
     */
    private StandardEvaluationContext buildContext(Map<String, Object> variables) {
        StandardEvaluationContext context = new StandardEvaluationContext();
        context.setVariables(variables == null ? Map.of() : variables);
        context.setBeanResolver(this::resolveBean);
        context.setTypeLocator(typeName -> {
            throw new EvaluationException("流程表达式不允许引用类型: " + typeName);
        });
        context.setConstructorResolvers(List.of());
        context.setMethodResolvers(List.of(this::resolveWhitelistedMethod));
        context.setPropertyAccessors(List.of(new MapAccessor(false)));
        return context;
    }

    /**
     * 只解析白名单中的 Bean，其他名称（包括不存在的名称）一律拒绝
     */
    private Object resolveBean(EvaluationContext context, String beanName) throws AccessException {
        if (!BEAN_WHITELIST.contains(beanName)) {
            throw new EvaluationException("流程表达式不允许引用白名单之外的 Bean: " + beanName);
        }
        try {
            return beanFactory.getBean(beanName);
        } catch (BeansException e) {
            throw new EvaluationException("流程表达式引用的 Bean 不可用: " + beanName, e);
        }
    }

    /**
     * 只允许调用白名单 Bean 实例自身的公开实例方法（不含 {@link Object} 声明的方法）；
     * 其他目标（变量、其他对象）上的方法一律解析失败
     */
    private MethodExecutor resolveWhitelistedMethod(EvaluationContext context, Object target, String name,
                                                    List<org.springframework.core.convert.TypeDescriptor> argumentTypes)
        throws AccessException {
        if (target != null) {
            for (String beanName : BEAN_WHITELIST) {
                Object bean = lookupBean(beanName);
                if (bean == null || bean != target) {
                    continue;
                }
                if (declaresMethod(ClassUtils.getUserClass(bean), name)) {
                    return instanceMethodResolver.resolve(context, target, name, argumentTypes);
                }
                return null;
            }
        }
        return null;
    }

    private Object lookupBean(String beanName) {
        try {
            return beanFactory.getBean(beanName);
        } catch (BeansException e) {
            return null;
        }
    }

    /**
     * @param beanClass Bean 的用户类
     * @param name      方法名
     * @return 是否有该方法名的公开实例方法且不是 {@link Object} 声明的
     */
    private static boolean declaresMethod(Class<?> beanClass, String name) {
        for (Method method : beanClass.getMethods()) {
            if (method.getName().equals(name) && method.getDeclaringClass() != Object.class) {
                return true;
            }
        }
        return false;
    }

}
