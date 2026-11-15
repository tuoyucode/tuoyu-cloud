package org.tuoyu.workflow.rule;

import org.dromara.warm.flow.core.strategy.ConditionStrategy;

import java.util.Map;

/**
 * 条件的 SpEL 表达式（{@code spel@@#{…}}）：求值结果按布尔值解释
 *
 * @author tuoyu
 */
class SpelConditionStrategy implements ConditionStrategy {

    private final FlowExpressionEvaluator evaluator;

    SpelConditionStrategy(FlowExpressionEvaluator evaluator) {
        this.evaluator = evaluator;
    }

    @Override
    public String getType() {
        return "spel";
    }

    @Override
    public Boolean eval(String expression, Map<String, Object> variable) {
        return Boolean.TRUE.equals(evaluator.evaluate(expression, variable));
    }

}
