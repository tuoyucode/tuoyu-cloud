package org.tuoyu.workflow.rule;

import org.dromara.warm.flow.core.strategy.HandlerStrategy;

import java.util.Map;

/**
 * 办理人的 SpEL 表达式（{@code #{…}}）：求值结果作为办理人（单个值或集合，由接口的默认实现转为字符串列表）
 *
 * @author tuoyu
 */
class SpelHandlerStrategy implements HandlerStrategy {

    private final FlowExpressionEvaluator evaluator;

    SpelHandlerStrategy(FlowExpressionEvaluator evaluator) {
        this.evaluator = evaluator;
    }

    @Override
    public String getType() {
        return "#";
    }

    @Override
    public Object preEval(String expression, Map<String, Object> variable) {
        return evaluator.evaluate(expression, variable);
    }

}
