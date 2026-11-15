package org.tuoyu.workflow.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.tuoyu.common.core.enums.BusinessStatusEnum;
import org.tuoyu.system.api.RemoteUserService;
import org.tuoyu.system.api.domain.vo.RemoteUserVo;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.enums.MessageTypeEnum;
import org.tuoyu.workflow.event.WorkflowCopyEvent;
import org.tuoyu.workflow.event.WorkflowResultMessageEvent;
import org.tuoyu.workflow.event.WorkflowTaskMessageEvent;
import org.tuoyu.workflow.service.IFlwCommonService;
import org.tuoyu.workflow.service.IFlwTaskService;

import java.util.List;

/**
 * 工作流内部事件的接收方：抄送登记、待办消息与结果消息在办理事务中同步处理，
 * 消息的实际发送时机由消息服务保证在事务提交之后
 *
 * @author tuoyu
 */
@Slf4j
@RequiredArgsConstructor
@Component
@ConditionalOnEnable
public class WorkflowSideEffectListener {

    private final IFlwTaskService flwTaskService;
    private final IFlwCommonService flwCommonService;
    private final RemoteUserService remoteUserService;

    /**
     * 登记本次办理的抄送记录
     *
     * @param event 抄送事件
     */
    @EventListener
    public void handleCopy(WorkflowCopyEvent event) {
        flwTaskService.setCopy(event.task(), event.flowCopyList());
    }

    /**
     * 通知流程实例的当前办理人有新任务待处理
     *
     * @param event 待办消息事件
     */
    @EventListener
    public void handleTaskMessage(WorkflowTaskMessageEvent event) {
        flwCommonService.sendMessage(event.flowName(), event.instanceId(), event.messageType(), event.notice());
    }

    /**
     * 通知流程发起人办理结果：只有已完成、已退回有结果可告知，
     * 发起人不存在于系统用户中时不发送
     *
     * @param event 结果消息事件
     */
    @EventListener
    public void handleResultMessage(WorkflowResultMessageEvent event) {
        if (!BusinessStatusEnum.FINISH.getStatus().equals(event.status())
            && !BusinessStatusEnum.BACK.getStatus().equals(event.status())) {
            return;
        }
        Long createBy;
        try {
            createBy = Long.valueOf(event.createBy());
        } catch (NumberFormatException e) {
            log.info("流程结果消息的发起人不是用户 ID，跳过发送：流程 {}，发起人 {}", event.flowName(), event.createBy());
            return;
        }
        BusinessStatusEnum status = BusinessStatusEnum.getByStatus(event.status());
        if (status == null) {
            return;
        }
        List<RemoteUserVo> initiators = remoteUserService.selectListByIds(List.of(createBy));
        if (initiators == null || initiators.isEmpty()) {
            return;
        }
        List<String> messageType = event.messageType() == null || event.messageType().isEmpty()
            ? List.of(MessageTypeEnum.SYSTEM_MESSAGE.getCode()) : event.messageType();
        flwCommonService.sendResultMessage(event.flowName(), status, messageType, initiators);
    }

}
