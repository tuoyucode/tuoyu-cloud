package org.tuoyu.workflow.rule;

import org.dromara.warm.flow.core.strategy.VoteSignStrategy;

import java.util.Map;

/**
 * 票签的 SpEL 表达式（{@code spel@@#{…}}）：求值结果按布尔值解释
 *
 * @author tuoyu
 */
class SpelVoteSignStrategy implements VoteSignStrategy {

    private final FlowExpressionEvaluator evaluator;

    SpelVoteSignStrategy(FlowExpressionEvaluator evaluator) {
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
