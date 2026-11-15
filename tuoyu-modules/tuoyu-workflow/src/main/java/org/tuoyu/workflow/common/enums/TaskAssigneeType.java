package org.tuoyu.workflow.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 流程用户类型：任务与办理人的关联关系（{@code flow_user.type}）
 *
 * @author tuoyu
 */
@Getter
@AllArgsConstructor
public enum TaskAssigneeType {

    /**
     * 待办任务的审批人权限
     */
    APPROVER("1", "待办任务的审批人权限"),

    /**
     * 待办任务的转办人权限
     */
    TRANSFER("2", "待办任务的转办人权限"),

    /**
     * 待办任务的委托人权限
     */
    DELEGATE("3", "待办任务的委托人权限"),

    /**
     * 待办任务的抄送人权限
     */
    COPY("4", "待办任务的抄送人权限");

    /**
     * 类型编码，即 {@code flow_user.type}
     */
    private final String code;

    /**
     * 类型描述
     */
    private final String description;

}
