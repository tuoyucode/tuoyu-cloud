package org.tuoyu.workflow.rule;

import org.dromara.warm.flow.core.strategy.VoteSignStrategy;

import java.util.Map;

/**
 * 票签的简化表达式（{@code default@@${…}}）：改写为 SpEL 后按 SpEL 求值
 *
 * @author tuoyu
 */
class DefaultVoteSignStrategy implements VoteSignStrategy {

    private final FlowExpressionEvaluator evaluator;

    DefaultVoteSignStrategy(FlowExpressionEvaluator evaluator) {
        this.evaluator = evaluator;
    }

    @Override
    public String getType() {
        return "default";
    }

    @Override
    public Boolean eval(String expression, Map<String, Object> variable) {
        return Boolean.TRUE.equals(evaluator.evaluate(DefaultConditionStrategy.toSpel(expression, variable), variable));
    }

}
