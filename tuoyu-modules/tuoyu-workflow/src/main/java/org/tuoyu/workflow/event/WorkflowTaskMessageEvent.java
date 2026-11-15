package org.tuoyu.workflow.event;

import java.util.List;

/**
 * 流程待办消息：办理产生了新任务时通知实例的当前办理人
 *
 * @param flowName    流程名称
 * @param instanceId  流程实例 ID
 * @param messageType 消息类型
 * @param notice      通知内容
 * @author tuoyu
 */
public record WorkflowTaskMessageEvent(String flowName, Long instanceId, List<String> messageType, String notice) {

    public WorkflowTaskMessageEvent {
        if (messageType != null && !messageType.isEmpty()) {
            messageType = List.copyOf(messageType);
        }
    }

}
