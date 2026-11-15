package org.tuoyu.workflow.rule;

import org.dromara.warm.flow.core.strategy.ConditionStrategy;
import org.dromara.warm.flow.core.strategy.ExpressionStrategy;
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
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;
import org.tuoyu.workflow.common.ConditionalOnEnable;

import java.util.List;

/**
 * 流程表达式策略的注册：容器就绪后把 Warm-Flow 自带的 SpEL 策略（可引用容器中的任意 Bean、构造白名单类型）
 * 替换为本模块限定求值范围的策略，见 {@link FlowExpressionEvaluator}。
 * 注册只在启动时进行一次（策略列表是静态的、非线程安全，运行中不要修改）
 *
 * @author tuoyu
 */
@ConditionalOnEnable
@Component
public class FlowExpressionRegistrar implements SmartInitializingSingleton {

    /**
     * Warm-Flow 的 SpEL 插件注册的策略，求值范围过宽，全部移除
     */
    private static final List<Class<?>> WARM_FLOW_SPEL_STRATEGIES = List.of(
        ConditionStrategySpel.class,
        ConditionStrategyDefault.class,
        HandlerStrategySpel.class,
        ListenerStrategySpel.class,
        VoteSignStrategySpel.class,
        VoteSignStrategyDefault.class);

    /**
     * 本模块的策略类：容器重建时先移除此前注册的实例，避免重复
     */
    private static final List<Class<?>> OWN_STRATEGIES = List.of(
        SpelHandlerStrategy.class,
        SpelListenerStrategy.class,
        SpelConditionStrategy.class,
        DefaultConditionStrategy.class,
        SpelVoteSignStrategy.class,
        DefaultVoteSignStrategy.class);

    private final FlowExpressionEvaluator evaluator;

    public FlowExpressionRegistrar(FlowExpressionEvaluator evaluator) {
        this.evaluator = evaluator;
    }

    /**
     * 全部单例创建之后执行：此时 Warm-Flow 的自动配置已注册它的策略，在此覆盖。
     * 内置的非 SpEL 策略（${变量}、eq@@ 等比较条件）不动
     */
    @Override
    public void afterSingletonsInstantiated() {
        clearStrategies(ConditionStrategy.EXPRESSION_STRATEGY_LIST);
        clearStrategies(HandlerStrategy.EXPRESSION_STRATEGY_LIST);
        clearStrategies(ListenerStrategy.EXPRESSION_STRATEGY_LIST);
        clearStrategies(VoteSignStrategy.EXPRESSION_STRATEGY_LIST);

        ExpressionUtil.setExpression(new SpelHandlerStrategy(evaluator));
        ExpressionUtil.setExpression(new SpelListenerStrategy(evaluator));
        ExpressionUtil.setExpression(new SpelConditionStrategy(evaluator));
        ExpressionUtil.setExpression(new DefaultConditionStrategy(evaluator));
        ExpressionUtil.setExpression(new SpelVoteSignStrategy(evaluator));
        ExpressionUtil.setExpression(new DefaultVoteSignStrategy(evaluator));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void clearStrategies(List strategies) {
        strategies.removeIf(strategy -> strategy instanceof ExpressionStrategy
            && (WARM_FLOW_SPEL_STRATEGIES.contains(strategy.getClass()) || OWN_STRATEGIES.contains(strategy.getClass())));
    }

}
