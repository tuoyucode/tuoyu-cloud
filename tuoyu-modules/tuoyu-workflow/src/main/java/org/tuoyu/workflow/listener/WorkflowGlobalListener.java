package org.tuoyu.workflow.listener;

import cn.hutool.core.convert.Convert;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.warm.flow.core.FlowEngine;
import org.dromara.warm.flow.core.dto.FlowParams;
import org.dromara.warm.flow.core.entity.Definition;
import org.dromara.warm.flow.core.entity.Instance;
import org.dromara.warm.flow.core.entity.Node;
import org.dromara.warm.flow.core.entity.Task;
import org.dromara.warm.flow.core.listener.GlobalListener;
import org.dromara.warm.flow.core.listener.ListenerVariable;
import org.springframework.stereotype.Component;
import org.tuoyu.common.core.enums.BusinessStatusEnum;
import org.tuoyu.common.core.utils.SpringUtils;
import org.tuoyu.common.core.utils.StringUtils;
import org.tuoyu.system.api.RemoteUserService;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.constant.FlowConstant;
import org.tuoyu.workflow.common.enums.TaskStatusEnum;
import org.tuoyu.workflow.domain.bo.FlowCopyBo;
import org.tuoyu.workflow.domain.vo.NodeExtVo;
import org.tuoyu.workflow.event.WorkflowCopyEvent;
import org.tuoyu.workflow.event.WorkflowResultMessageEvent;
import org.tuoyu.workflow.event.WorkflowTaskMessageEvent;
import org.tuoyu.workflow.handler.FlowProcessEventHandler;
import org.tuoyu.workflow.service.IFlwCommonService;
import org.tuoyu.workflow.service.IFlwInstanceService;
import org.tuoyu.workflow.service.IFlwNodeExtService;
import org.tuoyu.workflow.service.IFlwTaskService;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Warm-Flow 全局监听器：任务开始办理时按节点扩展属性补默认抄送人与自定义参数，
 * 分派新任务时解析“状态:节点编码”变量指定的办理人并固定申请人节点的办理人，
 * 任务办理完成后发布流程事件、登记抄送与发送消息。一次性变量用完即从实例中清除，
 * 避免影响下一次办理
 *
 * @author tuoyu
 */
@Slf4j
@RequiredArgsConstructor
@Component
@ConditionalOnEnable
public class WorkflowGlobalListener implements GlobalListener {

    private final IFlwTaskService flwTaskService;
    private final IFlwInstanceService flwInstanceService;
    private final FlowProcessEventHandler eventHandler;
    private final IFlwCommonService flwCommonService;
    private final IFlwNodeExtService nodeExtService;
    private final RemoteUserService remoteUserService;

    /**
     * 任务创建时尚无办理上下文，分派与完成时统一处理
     */
    @Override
    public void create(ListenerVariable listenerVariable) {
        // 无需处理
    }

    /**
     * 任务开始办理：节点扩展属性中的抄送对象作为默认抄送名单（本次办理已给出的名单不覆盖），
     * 节点自定义参数写入流程变量（覆盖同名项）
     */
    @Override
    public void start(ListenerVariable listenerVariable) {
        Node node = listenerVariable.getNode();
        if (node == null || StringUtils.isBlank(node.getExt())) {
            return;
        }
        Map<String, Object> variable = listenerVariable.getVariable();
        if (variable == null || variable.isEmpty()) {
            // 与引擎的约定：没有变量时写入的新 Map 不会回传，这里只用于解析扩展属性
            variable = new HashMap<>(16);
        }
        NodeExtVo nodeExt = nodeExtService.parseNodeExt(node.getExt(), variable);
        applyDefaultCopies(nodeExt, variable);
        if (nodeExt.getVariables() != null && !nodeExt.getVariables().isEmpty()) {
            variable.putAll(nodeExt.getVariables());
        }
    }

    /**
     * 分派新任务的办理人：办理时“pass:节点编码”指定的办理人用一次后即删除，
     * 退回时“back:节点编码”保留供以后重复退回使用；申请人节点的办理人固定为发起人
     */
    @Override
    public void assignment(ListenerVariable listenerVariable) {
        Instance instance = listenerVariable.getInstance();
        List<Task> nextTasks = listenerVariable.getNextTasks();
        if (instance == null || nextTasks == null || nextTasks.isEmpty()) {
            return;
        }
        String hisStatus = listenerVariable.getFlowParams() == null ? null
            : listenerVariable.getFlowParams().getHisStatus();
        boolean resolveByStatus = TaskStatusEnum.PASS.getStatus().equals(hisStatus)
            || TaskStatusEnum.BACK.getStatus().equals(hisStatus);
        Map<String, Object> variable = listenerVariable.getVariable();
        String applyNodeCode = flwCommonService.applyNodeCode(listenerVariable.getDefinition().getId());
        for (Task task : nextTasks) {
            if (task == null) {
                continue;
            }
            if (resolveByStatus && variable != null) {
                String key = hisStatus + ":" + task.getNodeCode();
                Object value = variable.get(key);
                if (value != null && StringUtils.isNotBlank(String.valueOf(value))) {
                    task.setPermissionList(splitIds(value));
                    if (TaskStatusEnum.PASS.getStatus().equals(hisStatus)) {
                        variable.remove(key);
                        FlowEngine.insService().removeVariables(instance.getId(), key);
                    }
                }
            }
            if (applyNodeCode != null && applyNodeCode.equals(task.getNodeCode())
                && StringUtils.isNotBlank(instance.getCreateBy())) {
                task.setPermissionList(List.of(instance.getCreateBy()));
            }
        }
    }

    /**
     * 当前任务办理完成后：申请人提交发布 submit 事件；流程到达终态或退回时发布状态事件并通知发起人；
     * 为每个新任务发布任务事件；办理（通过）与退回时登记抄送、发送待办消息
     */
    @Override
    public void finish(ListenerVariable listenerVariable) {
        Instance instance = listenerVariable.getInstance();
        Definition definition = listenerVariable.getDefinition();
        Task task = listenerVariable.getTask();
        List<Task> nextTasks = listenerVariable.getNextTasks() == null ? List.of() : listenerVariable.getNextTasks();
        FlowParams flowParams = listenerVariable.getFlowParams();

        Map<String, Object> params = new HashMap<>(8);
        Map<String, Object> variable = new HashMap<>(8);
        if (flowParams != null) {
            params.put("hisTaskExt", flowParams.getHisTaskExt());
            params.put("handler", flowParams.getHandler());
            params.put("message", flowParams.getMessage());
            if (flowParams.getVariable() != null) {
                // 直接使用办理变量，提交事件把它作为事件参数原样发布
                variable = flowParams.getVariable();
            }
        }

        String flowStatus = resolveFlowStatus(instance);
        String applyNodeCode = flwCommonService.applyNodeCode(definition.getId());
        boolean backToApplicant = false;
        if (Boolean.TRUE.equals(variable.get(FlowConstant.SUBMIT))) {
            eventHandler.processHandler(definition.getFlowCode(), instance, flowStatus, variable, true);
        } else {
            if (flowStatus != null) {
                eventHandler.processHandler(definition.getFlowCode(), instance, flowStatus, params, false);
                publishResultMessage(definition, flowStatus, instance, variable);
            }
            backToApplicant = !BusinessStatusEnum.initialState(instance.getFlowStatus()) && task != null
                && nextTasks.size() == 1 && applyNodeCode != null
                && applyNodeCode.equals(nextTasks.getFirst().getNodeCode());
            if (backToApplicant) {
                eventHandler.processHandler(definition.getFlowCode(), instance, BusinessStatusEnum.BACK.getStatus(),
                    params, false);
                publishResultMessage(definition, BusinessStatusEnum.BACK.getStatus(), instance, variable);
                instance.setFlowStatus(BusinessStatusEnum.BACK.getStatus());
                FlowEngine.insService().updateById(instance);
            }
        }
        for (Task nextTask : nextTasks) {
            eventHandler.processTaskHandler(definition.getFlowCode(), instance, nextTask, params);
        }
        if (flowParams == null || (!TaskStatusEnum.PASS.getStatus().equals(flowParams.getHisStatus())
            && !TaskStatusEnum.BACK.getStatus().equals(flowParams.getHisStatus()))) {
            // 抄送与待办消息只在办理、退回时处理
            return;
        }
        publishCopyEvent(task, variable);
        if (!backToApplicant) {
            publishTaskMessageEvent(definition, instance, variable);
        }
        FlowEngine.insService().removeVariables(instance.getId(), FlowConstant.FLOW_COPY_LIST,
            FlowConstant.MESSAGE_TYPE, FlowConstant.MESSAGE_NOTICE, FlowConstant.SUBMIT);
    }

    /**
     * 流程状态：实例已处于初始状态（撤销、退回、作废、终止）时保持该状态；
     * 否则实例下没有运行中的任务时标记为已完成；否则为 null（流程尚在中间环节）
     */
    private String resolveFlowStatus(Instance instance) {
        if (StringUtils.isNotBlank(instance.getFlowStatus())
            && BusinessStatusEnum.initialState(instance.getFlowStatus())) {
            return instance.getFlowStatus();
        }
        if (flwTaskService.isTaskEnd(instance.getId())) {
            flwInstanceService.updateStatus(instance.getId(), BusinessStatusEnum.FINISH.getStatus());
            return BusinessStatusEnum.FINISH.getStatus();
        }
        return null;
    }

    /**
     * 流程到达终态或退回时通知发起人办理结果
     */
    private void publishResultMessage(Definition definition, String status, Instance instance,
                                      Map<String, Object> variable) {
        boolean finished = BusinessStatusEnum.FINISH.getStatus().equals(status)
            || BusinessStatusEnum.BACK.getStatus().equals(status);
        if (!finished || StringUtils.isBlank(instance.getCreateBy())) {
            return;
        }
        Object messageType = variable.get(FlowConstant.MESSAGE_TYPE);
        List<String> types = messageType instanceof List<?> list && !list.isEmpty()
            ? list.stream().map(String::valueOf).toList() : null;
        SpringUtils.context().publishEvent(
            new WorkflowResultMessageEvent(definition.getFlowName(), status, instance.getCreateBy(), types));
    }

    /**
     * 本次办理给出了抄送名单时登记抄送
     */
    private void publishCopyEvent(Task task, Map<String, Object> variable) {
        Object copies = variable.get(FlowConstant.FLOW_COPY_LIST);
        if (!(copies instanceof List<?> list)) {
            return;
        }
        List<FlowCopyBo> flowCopyList = list.stream()
            .filter(FlowCopyBo.class::isInstance)
            .map(FlowCopyBo.class::cast)
            .toList();
        SpringUtils.context().publishEvent(new WorkflowCopyEvent(task, flowCopyList));
    }

    /**
     * 办理产生了新任务时通知实例的当前办理人（退回到申请人节点时不通知，发起人会收到结果消息）
     */
    private void publishTaskMessageEvent(Definition definition, Instance instance, Map<String, Object> variable) {
        Object messageType = variable.get(FlowConstant.MESSAGE_TYPE);
        if (!(messageType instanceof List<?> types) || types.isEmpty()) {
            return;
        }
        List<String> typeList = types.stream().map(String::valueOf).toList();
        Object notice = variable.get(FlowConstant.MESSAGE_NOTICE);
        SpringUtils.context().publishEvent(new WorkflowTaskMessageEvent(definition.getFlowName(), instance.getId(),
            typeList, notice == null ? null : String.valueOf(notice)));
    }

    /**
     * 节点扩展属性中的抄送对象作为默认抄送名单：一次查出昵称，没有昵称时用空串
     */
    private void applyDefaultCopies(NodeExtVo nodeExt, Map<String, Object> variable) {
        if (nodeExt.getCopySettings() == null || nodeExt.getCopySettings().isEmpty()) {
            return;
        }
        List<Long> userIds = nodeExt.getCopySettings().stream()
            .map(Convert::toLong)
            .filter(Objects::nonNull)
            .distinct()
            .toList();
        if (userIds.isEmpty()) {
            return;
        }
        Map<Long, String> nicks = remoteUserService.selectUserNicksByIds(userIds);
        Map<Long, String> nickNames = nicks == null ? Map.of() : nicks;
        List<FlowCopyBo> copies = new ArrayList<>(userIds.size());
        for (Long userId : userIds) {
            FlowCopyBo copy = new FlowCopyBo();
            copy.setUserId(userId);
            copy.setNickName(nickNames.getOrDefault(userId, StringUtils.EMPTY));
            copies.add(copy);
        }
        variable.putIfAbsent(FlowConstant.FLOW_COPY_LIST, copies);
    }

    /**
     * 按逗号拆分办理人 ID（去空白、丢弃空项）
     */
    private List<String> splitIds(Object value) {
        return Arrays.stream(String.valueOf(value).split(","))
            .map(String::trim)
            .filter(id -> !id.isEmpty())
            .toList();
    }
}
