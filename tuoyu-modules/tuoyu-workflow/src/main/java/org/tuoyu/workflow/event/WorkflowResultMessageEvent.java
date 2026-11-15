package org.tuoyu.workflow.event;

import java.util.List;

/**
 * 流程办理结果消息：流程到达终态或退回到申请人时通知发起人
 *
 * @param flowName    流程名称
 * @param status      办理结果状态
 * @param createBy    发起人用户 ID（字符串）
 * @param messageType 消息类型，为空时由监听方使用站内信
 * @author tuoyu
 */
public record WorkflowResultMessageEvent(String flowName, String status, String createBy, List<String> messageType) {

    public WorkflowResultMessageEvent {
        if (messageType != null && !messageType.isEmpty()) {
            messageType = List.copyOf(messageType);
        }
    }

}
