package org.tuoyu.workflow.rule;

import org.dromara.warm.flow.core.exception.FlowException;
import org.dromara.warm.flow.core.strategy.ConditionStrategy;
import org.dromara.warm.flow.core.strategy.HandlerStrategy;
import org.dromara.warm.flow.core.strategy.ListenerStrategy;
import org.dromara.warm.flow.core.strategy.VoteSignStrategy;
import org.dromara.warm.flow.core.utils.ExpressionUtil;
import org.dromara.warm.plugin.modes.sb.expression.ConditionStrategyDefault;
import org.dromara.warm.plugin.modes.sb.expression.ConditionStrategySpel;
import org.dromara.warm.plugin.modes.sb.expression.HandlerStrategySpel;
import org.dromara.warm.plugin.modes.sb.expression.ListenerStrategySpel;
import org.dromara.warm.plugin.modes.sb.expression.VoteSignStrategyDefault;
import org.dromara.warm.plugin.modes.sb.expression.VoteSignStrategySpel;
import org.dromara.warm.plugin.modes.sb.helper.SpelHelper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.tuoyu.system.api.RemoteDeptService;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 流程表达式（办理人、条件、监听器、票签）的求值范围。
 * <p>
 * 与运行时相同的装配：先按 Warm-Flow 自带配置的顺序注册它的表达式策略，再由 Spring 装配本模块 {@code rule} 包中的组件
 * （其中的表达式组件在容器初始化完成后接管 SpEL 表达式的求值）。表达式只能使用传入的变量，
 * 只能引用白名单中的 Bean（{@code spelRuleComponent}），不能引用类型、调用构造器、调用白名单 Bean 以外的方法。
 */
@DisplayName("流程表达式：只能使用变量与白名单中的 Bean")
class FlowExpressionContractTest {

    private static final List<List<?>> LISTS = List.of(ConditionStrategy.EXPRESSION_STRATEGY_LIST,
        HandlerStrategy.EXPRESSION_STRATEGY_LIST, ListenerStrategy.EXPRESSION_STRATEGY_LIST,
        VoteSignStrategy.EXPRESSION_STRATEGY_LIST);
    private static final List<List<Object>> SNAPSHOTS = new ArrayList<>();

    private static AnnotationConfigApplicationContext context;
    private static RemoteDeptService deptService;
    private static SecretService secret;

    /**
     * 白名单之外的 Bean（例如能读写数据的服务）
     */
    public static class SecretService {
        public String secret() {
            return "secret";
        }
    }

    @BeforeAll
    static void start() {
        for (List<?> list : LISTS) {
            SNAPSHOTS.add(new ArrayList<>(list));
        }
        // Warm-Flow 自带配置（BeanConfig.initFlow）注册的表达式策略
        ExpressionUtil.setExpression(new ConditionStrategyDefault());
        ExpressionUtil.setExpression(new ConditionStrategySpel());
        ExpressionUtil.setExpression(new ListenerStrategySpel());
        ExpressionUtil.setExpression(new HandlerStrategySpel());
        ExpressionUtil.setExpression(new VoteSignStrategyDefault());
        ExpressionUtil.setExpression(new VoteSignStrategySpel());

        deptService = mock(RemoteDeptService.class);
        secret = mock(SecretService.class);
        context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources()
            .addFirst(new MapPropertySource("test", Map.of("warm-flow.enabled", "true")));
        context.getBeanFactory().registerSingleton("remoteDeptService", deptService);
        context.getBeanFactory().registerSingleton("secretService", secret);
        new SpelHelper().setApplicationContext(context);
        context.scan("org.tuoyu.workflow.rule");
        context.refresh();
    }

    @AfterAll
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void stop() {
        context.close();
        for (int i = 0; i < LISTS.size(); i++) {
            List list = LISTS.get(i);
            list.clear();
            list.addAll(SNAPSHOTS.get(i));
        }
    }

    @BeforeEach
    void resetMocks() {
        reset(deptService, secret);
        when(deptService.selectDeptLeaderById(10L)).thenReturn(5L);
        when(secret.secret()).thenReturn("secret");
        when(deptService.selectDeptLeaderById(11L)).thenReturn(null);
    }

    private static Map<String, Object> vars() {
        Map<String, Object> vars = new HashMap<>();
        vars.put("initiator", "7");
        vars.put("initiatorDeptId", 10L);
        vars.put("days", 5);
        Map<String, Object> entity = new HashMap<>();
        entity.put("amount", 1200);
        vars.put("entity", entity);
        return vars;
    }

    // ---------------------------------------------------------------- 仓库中已有的表达式

    @Test
    @DisplayName("种子数据中的办理人表达式：发起人 ${initiator}、发起人部门的负责人")
    void seedExpressions() {
        assertThat(ExpressionUtil.evalVariable("${initiator}", vars())).containsExactly("7");
        assertThat(ExpressionUtil.evalVariable("#{@spelRuleComponent.selectDeptLeaderById(#initiatorDeptId)}", vars()))
            .containsExactly("5");
    }

    @Test
    @DisplayName("白名单 Bean 的方法抛出的业务异常原样抛出")
    void beanExceptionPropagates() {
        Map<String, Object> vars = vars();
        vars.put("initiatorDeptId", 11L);
        assertThatThrownBy(() -> ExpressionUtil.evalVariable("#{@spelRuleComponent.selectDeptLeaderById(#initiatorDeptId)}", vars))
            .hasMessage("当前部门未设置负责人，请联系管理员操作。");
    }

    @Test
    @DisplayName("条件表达式：spel@@、default@@ 与内置的比较条件；变量按 Map 的下标读取")
    void conditions() {
        assertThat(ExpressionUtil.evalCondition("spel@@#{#days > 3}", vars())).isTrue();
        assertThat(ExpressionUtil.evalCondition("spel@@#{#days > 9}", vars())).isFalse();
        assertThat(ExpressionUtil.evalCondition("spel@@#{#entity['amount'] >= 1000}", vars())).isTrue();
        assertThat(ExpressionUtil.evalCondition("default@@${days > 3}", vars())).isTrue();
        assertThat(ExpressionUtil.evalCondition("gt@@days|3", vars())).isTrue();
        assertThat(ExpressionUtil.evalCondition("eq@@initiator|7", vars())).isTrue();
    }

    @Test
    @DisplayName("监听器与票签表达式")
    void listenerAndVoteSign() {
        assertThat(ExpressionUtil.evalListener("#{@spelRuleComponent.selectDeptLeaderById(#initiatorDeptId)}", vars())).isTrue();
        verify(deptService).selectDeptLeaderById(10L);
        Map<String, Object> vars = vars();
        vars.put("passRate", 60);
        assertThat(ExpressionUtil.evalVoteSign("spel@@#{#passRate >= 50}", vars)).isTrue();
        assertThat(ExpressionUtil.evalVoteSign("default@@${passRate >= 80}", vars)).isFalse();
    }

    // ---------------------------------------------------------------- 不允许的写法

    @Test
    @DisplayName("不能引用白名单以外的 Bean")
    void otherBeansRejected() {
        assertThatThrownBy(() -> ExpressionUtil.evalVariable("#{@secretService.secret()}", vars()))
            .isInstanceOf(FlowException.class);
        assertThatThrownBy(() -> ExpressionUtil.evalCondition("spel@@#{@secretService.secret() == 'secret'}", vars()))
            .isInstanceOf(FlowException.class);
        assertThatThrownBy(() -> ExpressionUtil.evalListener("#{@secretService.secret()}", vars()))
            .isInstanceOf(FlowException.class);
        verify(secret, never()).secret();
    }

    @Test
    @DisplayName("不能引用类型（违反限制时一律抛出 FlowException，接口返回 400）")
    void typeReferencesRejected() {
        assertThatThrownBy(() -> ExpressionUtil.evalVariable("#{T(java.lang.Math).max(1, 2)}", vars()))
            .isInstanceOf(FlowException.class);
        assertThatThrownBy(() -> ExpressionUtil.evalVariable("#{T(java.lang.String).valueOf(1)}", vars()))
            .isInstanceOf(FlowException.class);
    }

    @Test
    @DisplayName("不能调用构造器")
    void constructorsRejected() {
        assertThatThrownBy(() -> ExpressionUtil.evalVariable("#{new java.util.ArrayList()}", vars()))
            .isInstanceOf(FlowException.class);
        assertThatThrownBy(() -> ExpressionUtil.evalCondition("spel@@#{new java.lang.StringBuilder('a').length() == 1}", vars()))
            .isInstanceOf(FlowException.class);
    }

    @Test
    @DisplayName("不能在变量或白名单 Bean 上调用反射相关的方法，也不能调用变量的方法")
    void reflectionRejected() {
        assertThatThrownBy(() -> ExpressionUtil.evalVariable("#{#initiator.getClass()}", vars()))
            .isInstanceOf(FlowException.class);
        assertThatThrownBy(() -> ExpressionUtil.evalVariable("#{@spelRuleComponent.getClass()}", vars()))
            .isInstanceOf(FlowException.class);
        assertThatThrownBy(() -> ExpressionUtil.evalVariable("#{#initiator.concat('8')}", vars()))
            .isInstanceOf(FlowException.class);
    }

}
