package org.tuoyu.workflow.handler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.warm.flow.core.entity.Instance;
import org.dromara.warm.flow.core.entity.Task;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.tuoyu.workflow.api.event.ProcessDeleteEvent;
import org.tuoyu.workflow.api.event.ProcessEvent;
import org.tuoyu.workflow.api.event.ProcessTaskEvent;
import org.tuoyu.workflow.common.ConditionalOnEnable;

import java.util.Map;

/**
 * 流程事件组装与发布。业务模块按 {@link ProcessEvent} 等事件的字段推进单据，
 * 这些事件经消息总线投递到其他服务时没有事务保护，因此当前线程有活动事务时登记事务同步，
 * 只在提交之后发布：回滚时不发布，避免接收方按回滚掉的结果推进业务。
 * 提交之后某个事件发布失败只记日志，不影响已提交的办理结果与其他事件
 *
 * @author tuoyu
 */
@Slf4j
@RequiredArgsConstructor
@Component
@ConditionalOnEnable
public class FlowProcessEventHandler {

    private final ApplicationEventPublisher publisher;

    /**
     * 发布流程状态事件
     *
     * @param flowCode 流程定义编码
     * @param instance 流程实例
     * @param status   流程状态
     * @param params   办理参数
     * @param submit   是否申请人节点办理（重新提交）
     */
    public void processHandler(String flowCode, Instance instance, String status, Map<String, Object> params,
                               boolean submit) {
        ProcessEvent event = new ProcessEvent();
        event.setFlowCode(flowCode);
        event.setInstanceId(instance.getId());
        event.setBusinessId(instance.getBusinessId());
        event.setNodeType(instance.getNodeType());
        event.setNodeCode(instance.getNodeCode());
        event.setNodeName(instance.getNodeName());
        event.setStatus(status);
        event.setParams(params);
        event.setSubmit(submit);
        publish(event);
        log.info("发布流程事件：流程编码 {}，实例 {}，状态 {}，申请人提交 {}", flowCode, instance.getId(), status, submit);
    }

    /**
     * 发布新任务事件
     *
     * @param flowCode 流程定义编码
     * @param instance 流程实例
     * @param nextTask 新生成的任务
     * @param params   办理参数
     */
    public void processTaskHandler(String flowCode, Instance instance, Task nextTask, Map<String, Object> params) {
        ProcessTaskEvent event = new ProcessTaskEvent();
        event.setFlowCode(flowCode);
        event.setInstanceId(instance.getId());
        event.setBusinessId(instance.getBusinessId());
        event.setNodeType(nextTask.getNodeType());
        event.setNodeCode(nextTask.getNodeCode());
        event.setNodeName(nextTask.getNodeName());
        event.setTaskId(nextTask.getId());
        event.setStatus(instance.getFlowStatus());
        event.setParams(params);
        publish(event);
        log.info("发布流程任务事件：流程编码 {}，实例 {}，任务 {}，节点 {}", flowCode, instance.getId(), nextTask.getId(),
            nextTask.getNodeCode());
    }

    /**
     * 发布流程删除事件
     *
     * @param flowCode   流程定义编码
     * @param businessId 业务 ID
     */
    public void processDeleteHandler(String flowCode, String businessId) {
        ProcessDeleteEvent event = new ProcessDeleteEvent();
        event.setFlowCode(flowCode);
        event.setBusinessId(businessId);
        publish(event);
        log.info("发布流程删除事件：流程编码 {}，业务 ID {}", flowCode, businessId);
    }

    /**
     * 有活动事务时在提交后发布（保持发布顺序），否则立即发布
     */
    private void publish(Object event) {
        if (TransactionSynchronizationManager.isSynchronizationActive()
            && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        publisher.publishEvent(event);
                    } catch (RuntimeException e) {
                        log.error("流程事件在事务提交后发布失败：{}", event, e);
                    }
                }
            });
            return;
        }
        publisher.publishEvent(event);
    }

}
