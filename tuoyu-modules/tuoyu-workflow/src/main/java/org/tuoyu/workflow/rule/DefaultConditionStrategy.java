package org.tuoyu.workflow.rule;

import org.dromara.warm.flow.core.strategy.ConditionStrategy;

import java.util.Map;

/**
 * 条件的简化表达式（{@code default@@${…}}）：把 {@code $} 引用的变量名改写为 SpEL 变量后按 SpEL 求值，
 * 与流程设计器的默认写法保持一致
 *
 * @author tuoyu
 */
class DefaultConditionStrategy implements ConditionStrategy {

    private final FlowExpressionEvaluator evaluator;

    DefaultConditionStrategy(FlowExpressionEvaluator evaluator) {
        this.evaluator = evaluator;
    }

    @Override
    public String getType() {
        return "default";
    }

    @Override
    public Boolean eval(String expression, Map<String, Object> variable) {
        return Boolean.TRUE.equals(evaluator.evaluate(toSpel(expression, variable), variable));
    }

    /**
     * 与 Warm-Flow 的 default 策略相同的文本替换：全部 {@code $} 换为 {@code #}，
     * 表达式中出现的每个变量名前加 {@code #}
     */
    static String toSpel(String expression, Map<String, Object> variable) {
        String result = expression.replace("$", "#");
        for (String name : variable.keySet()) {
            if (result.contains(name)) {
                result = result.replace(name, "#" + name);
            }
        }
        return result;
    }

}
