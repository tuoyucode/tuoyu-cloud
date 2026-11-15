package org.tuoyu.workflow.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 任务运行时操作：委派、转办、加签、减签
 *
 * @author tuoyu
 */
@Getter
@AllArgsConstructor
public enum TaskOperationEnum {

    /**
     * 委派
     */
    DELEGATE_TASK("delegateTask", "委派"),

    /**
     * 转办
     */
    TRANSFER_TASK("transferTask", "转办"),

    /**
     * 加签
     */
    ADD_SIGNATURE("addSignature", "加签"),

    /**
     * 减签
     */
    REDUCTION_SIGNATURE("reductionSignature", "减签");

    /**
     * 操作编码，接口传入
     */
    private final String code;

    /**
     * 操作描述
     */
    private final String desc;

    /**
     * 按编码查找操作
     *
     * @param code 操作编码
     * @return 对应的操作，没有时为 null
     */
    public static TaskOperationEnum getByCode(String code) {
        return Arrays.stream(values()).filter(operation -> operation.getCode().equals(code)).findFirst().orElse(null);
    }

}
