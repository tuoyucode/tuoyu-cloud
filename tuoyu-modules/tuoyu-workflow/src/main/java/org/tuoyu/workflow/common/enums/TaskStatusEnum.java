package org.tuoyu.workflow.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 任务状态：历史任务的 {@code flow_status}，取值保存在历史记录中并与字典 {@code wf_task_status} 对应，不能变更
 *
 * @author tuoyu
 */
@Getter
@AllArgsConstructor
public enum TaskStatusEnum {

    /**
     * 撤销
     */
    CANCEL("cancel", "撤销"),

    /**
     * 通过
     */
    PASS("pass", "通过"),

    /**
     * 待审核
     */
    WAITING("waiting", "待审核"),

    /**
     * 作废
     */
    INVALID("invalid", "作废"),

    /**
     * 退回
     */
    BACK("back", "退回"),

    /**
     * 终止
     */
    TERMINATION("termination", "终止"),

    /**
     * 转办
     */
    TRANSFER("transfer", "转办"),

    /**
     * 委托
     */
    DEPUTE("depute", "委托"),

    /**
     * 抄送
     */
    COPY("copy", "抄送"),

    /**
     * 加签
     */
    SIGN("sign", "加签"),

    /**
     * 减签
     */
    SIGN_OFF("sign_off", "减签"),

    /**
     * 超时
     */
    TIMEOUT("timeout", "超时");

    /**
     * 状态编码，即 {@code flow_status}
     */
    private final String status;

    /**
     * 状态描述
     */
    private final String desc;

    /**
     * 状态是否为“通过”或“退回”（办理完成的两种结局，区分大小写）
     *
     * @param status 状态编码
     * @return true 表示通过或退回
     */
    public static boolean isPassOrBack(String status) {
        return PASS.status.equals(status) || BACK.status.equals(status);
    }

}
