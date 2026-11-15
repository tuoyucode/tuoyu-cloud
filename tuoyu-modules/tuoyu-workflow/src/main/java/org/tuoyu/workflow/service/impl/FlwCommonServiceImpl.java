package org.tuoyu.workflow.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.warm.flow.core.FlowEngine;
import org.dromara.warm.flow.core.entity.Node;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.tuoyu.common.core.enums.BusinessStatusEnum;
import org.tuoyu.common.core.enums.PushSourceEnum;
import org.tuoyu.common.core.enums.PushTypeEnum;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.core.utils.SpringUtils;
import org.tuoyu.common.core.utils.StringUtils;
import org.tuoyu.common.core.utils.ThreadUtils;
import org.tuoyu.common.rpc.fallback.RemoteFallback;
import org.tuoyu.resource.api.RemoteMailService;
import org.tuoyu.resource.api.RemoteMessageService;
import org.tuoyu.resource.api.domain.RemotePushPayLoad;
import org.tuoyu.system.api.domain.vo.RemoteUserVo;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.enums.MessageTypeEnum;
import org.tuoyu.workflow.service.IFlwCommonService;
import org.tuoyu.workflow.service.IFlwTaskService;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static org.tuoyu.workflow.common.constant.FlowConstant.PATH_MY_DOCUMENT;
import static org.tuoyu.workflow.common.constant.FlowConstant.PATH_TASK_WAITING;

/**
 * 流程消息与流程公共查询 服务层实现。
 * 消息在办理事务中产生，提交后才发送（回滚时不发送），避免用户收到实际没有生效的通知
 *
 * @author tuoyu
 */
@ConditionalOnEnable
@Slf4j
@RequiredArgsConstructor
@Service
public class FlwCommonServiceImpl implements IFlwCommonService {

    private final RemoteMessageService messageService;
    private final RemoteMailService mailService;

    /**
     * 任务服务在调用时经容器取得：任务服务依赖本服务，不能在构造器中相互注入
     */
    private IFlwTaskService taskService() {
        return SpringUtils.getBean(IFlwTaskService.class);
    }

    @Override
    public void sendMessage(String flowName, Long instId, List<String> messageType, String message) {
        if (messageType == null || messageType.isEmpty()) {
            return;
        }
        List<org.dromara.warm.flow.orm.entity.FlowTask> tasks = taskService().selectByInstId(instId);
        if (tasks == null || tasks.isEmpty()) {
            return;
        }
        List<Long> taskIds = tasks.stream()
            .map(org.dromara.warm.flow.orm.entity.FlowTask::getId)
            .filter(Objects::nonNull)
            .toList();
        if (taskIds.isEmpty()) {
            return;
        }
        String content = StringUtils.isNotBlank(message) ? message
            : "有新的【" + flowName + "】单据已经提交至您，请您及时处理。";
        // 办理人用不校验读取权限的内部查询：当前用户是上一节点的审批人，通常读不到下一节点的任务
        List<RemoteUserVo> handlers = taskService().selectHandlersByTaskIds(taskIds);
        if (handlers == null || handlers.isEmpty()) {
            return;
        }
        sendMessage(messageType, content, "单据审批提醒", handlers, PATH_TASK_WAITING);
    }

    @Override
    public void sendMessage(List<String> messageType, String message, String subject, List<RemoteUserVo> userList,
                            String path) {
        if (messageType == null || messageType.isEmpty() || userList == null || userList.isEmpty()) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()
            && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatch(messageType, message, subject, userList, path);
                }
            });
            return;
        }
        dispatch(messageType, message, subject, userList, path);
    }

    @Override
    public void sendResultMessage(String flowName, BusinessStatusEnum status, List<String> messageType,
                                  List<RemoteUserVo> userList) {
        if (status == null || messageType == null || messageType.isEmpty() || userList == null || userList.isEmpty()) {
            return;
        }
        String message = "您发起的【" + flowName + "】单据审批" + status.getDesc() + "。";
        sendMessage(messageType, message, "单据审批提醒", userList, PATH_MY_DOCUMENT);
    }

    @Override
    public String applyNodeCode(Long definitionId) {
        List<Node> nodes = FlowEngine.nodeService().getFirstBetweenNode(definitionId, new HashMap<>());
        if (nodes == null || nodes.isEmpty() || StringUtils.isBlank(nodes.getFirst().getNodeCode())) {
            throw new ServiceException("流程定义缺少申请人节点，请检查流程定义配置");
        }
        return nodes.getFirst().getNodeCode();
    }

    /**
     * 按消息类型并行发送；消息只是通知，远程服务失败时按名称降级，不影响调用方
     */
    private void dispatch(List<String> messageType, String message, String subject, List<RemoteUserVo> userList,
                          String path) {
        List<Long> userIds = userList.stream().map(RemoteUserVo::getUserId).filter(Objects::nonNull).distinct().toList();
        Set<String> emails = new LinkedHashSet<>();
        for (RemoteUserVo user : userList) {
            if (StringUtils.isNotBlank(user.getEmail())) {
                emails.add(user.getEmail().trim());
            }
        }
        ThreadUtils.virtualInvokeAll(messageType.stream()
            .map(type -> (Runnable) () -> sendByType(type, message, subject, userIds, String.join(",", emails), path))
            .toArray(Runnable[]::new));
    }

    private void sendByType(String type, String message, String subject, List<Long> userIds, String emails, String path) {
        MessageTypeEnum messageType = MessageTypeEnum.getByCode(type);
        if (messageType == null) {
            return;
        }
        switch (messageType) {
            case SYSTEM_MESSAGE -> RemoteFallback.run("resource.message.workflow",
                () -> messageService.publishMessagePayload(userIds,
                    RemotePushPayLoad.of(PushTypeEnum.MESSAGE, PushSourceEnum.WORKFLOW, message, null, path)));
            case EMAIL_MESSAGE -> RemoteFallback.run("resource.mail.workflow",
                () -> mailService.send(emails, subject, message));
            case SMS_MESSAGE -> log.info("流程消息暂不支持短信通道，接收人数: {}，内容: {}", userIds.size(), message);
        }
    }

}
