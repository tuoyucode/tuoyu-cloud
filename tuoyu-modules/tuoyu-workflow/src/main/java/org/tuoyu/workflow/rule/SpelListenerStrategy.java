package org.tuoyu.workflow.rule;

import org.dromara.warm.flow.core.strategy.ListenerStrategy;

import java.util.Map;

/**
 * 监听器的 SpEL 表达式（{@code #{…}}）：只要能完成求值即视为监听器执行成功
 *
 * @author tuoyu
 */
class SpelListenerStrategy implements ListenerStrategy {

    private final FlowExpressionEvaluator evaluator;

    SpelListenerStrategy(FlowExpressionEvaluator evaluator) {
        this.evaluator = evaluator;
    }

    @Override
    public String getType() {
        return "#";
    }

    @Override
    public Boolean eval(String expression, Map<String, Object> variable) {
        evaluator.evaluate(expression, variable);
        return true;
    }

}
