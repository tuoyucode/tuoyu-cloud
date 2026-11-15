package org.tuoyu.workflow.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 流程消息类型，办理人办理时选择用哪些渠道通知
 *
 * @author tuoyu
 */
@Getter
@AllArgsConstructor
public enum MessageTypeEnum {

    /**
     * 站内信
     */
    SYSTEM_MESSAGE("1", "站内信"),

    /**
     * 邮箱
     */
    EMAIL_MESSAGE("2", "邮箱"),

    /**
     * 短信
     */
    SMS_MESSAGE("3", "短信");

    /**
     * 类型编码，办理时保存在流程变量中
     */
    private final String code;

    /**
     * 类型描述
     */
    private final String desc;

    /**
     * 按编码查找消息类型
     *
     * @param code 类型编码
     * @return 对应的类型，没有时为 null
     */
    public static MessageTypeEnum getByCode(String code) {
        return Arrays.stream(values()).filter(type -> type.getCode().equals(code)).findFirst().orElse(null);
    }

}
