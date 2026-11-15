package org.tuoyu.workflow.service.impl;

import cn.dev33.satoken.exception.NotPermissionException;
import lombok.RequiredArgsConstructor;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.tuoyu.common.core.constant.HttpStatus;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.core.utils.StringUtils;
import org.tuoyu.workflow.api.domain.RemoteCompleteTask;
import org.tuoyu.workflow.api.domain.RemoteFlowCopy;
import org.tuoyu.workflow.api.domain.RemoteStartProcess;
import org.tuoyu.workflow.api.domain.RemoteStartProcessReturn;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.constant.FlowConstant;
import org.tuoyu.workflow.common.enums.MessageTypeEnum;
import org.tuoyu.workflow.domain.FlowInstanceBizExt;
import org.tuoyu.workflow.domain.bo.CompleteTaskBo;
import org.tuoyu.workflow.domain.bo.FlowCopyBo;
import org.tuoyu.workflow.domain.bo.StartProcessBo;
import org.tuoyu.workflow.service.IFlwInstanceService;
import org.tuoyu.workflow.service.IFlwTaskService;
import org.tuoyu.workflow.service.WorkflowService;

import java.util.List;
import java.util.Map;

/**
 * 通用工作流服务：业务模块发起、办理、查询审批流程的入口。
 * 请求对象是跨模块契约的类型，这里转换为工作流内部的请求对象；
 * 查看校验把无权限异常转换为带 403 的业务异常（跨服务时框架异常连同错误码传回）
 *
 * @author tuoyu
 */
@RequiredArgsConstructor
@Service
@ConditionalOnEnable
public class WorkflowServiceImpl implements WorkflowService {

    private final IFlwInstanceService instanceService;

    private final IFlwTaskService taskService;

    @Override
    public boolean deleteInstance(List<String> businessIds) {
        return instanceService.deleteByBusinessIds(businessIds);
    }

    @Override
    public String getBusinessStatusByTaskId(Long taskId) {
        FlowInstance instance = instanceService.selectByTaskId(taskId);
        return instance == null ? "" : StringUtils.defaultString(instance.getFlowStatus());
    }

    @Override
    public String getBusinessStatus(String businessId) {
        FlowInstance instance = instanceService.selectInstByBusinessId(businessId);
        return instance == null ? "" : StringUtils.defaultString(instance.getFlowStatus());
    }

    @Override
    public void setVariable(Long instanceId, Map<String, Object> variable) {
        instanceService.setVariable(instanceId, variable);
    }

    @Override
    public Map<String, Object> instanceVariable(Long instanceId) {
        return instanceService.instanceVariable(instanceId);
    }

    @Override
    public Long getInstanceIdByBusinessId(String businessId) {
        FlowInstance instance = instanceService.selectInstByBusinessId(businessId);
        return instance == null ? null : instance.getId();
    }

    @Override
    public void checkReadAccess(String businessId) {
        if (StringUtils.isBlank(businessId)) {
            throw new ServiceException("流程实例不存在", HttpStatus.NOT_FOUND);
        }
        FlowInstance instance = instanceService.selectInstByBusinessId(businessId);
        if (instance == null) {
            throw new ServiceException("流程实例不存在", HttpStatus.NOT_FOUND);
        }
        try {
            instanceService.checkInstanceReadAccess(instance.getId());
        } catch (NotPermissionException e) {
            throw new ServiceException("无权查看该流程", HttpStatus.FORBIDDEN);
        }
    }

    @Override
    public RemoteStartProcessReturn startWorkFlow(RemoteStartProcess startProcess) {
        return taskService.startWorkFlow(toStartBo(startProcess));
    }

    @Override
    public void completeTask(RemoteCompleteTask completeTask) {
        CompleteTaskBo bo = new CompleteTaskBo();
        bo.setTaskId(completeTask.getTaskId());
        bo.setFileId(completeTask.getFileId());
        bo.setMessage(completeTask.getMessage());
        bo.setMessageType(completeTask.getMessageType());
        bo.setNotice(completeTask.getNotice());
        bo.setHandler(completeTask.getHandler());
        bo.setExt(completeTask.getExt());
        // 变量原样传递：调用方可以设置 ignore 等内部变量（后台办理没有用户信息）
        bo.setVariables(completeTask.getVariables());
        bo.setFlowCopyList(toCopyList(completeTask.getFlowCopyList()));
        taskService.completeTask(bo);
    }

    @Override
    public void completeTask(Long taskId, String message) {
        CompleteTaskBo bo = new CompleteTaskBo();
        bo.setTaskId(taskId);
        bo.setMessage(message);
        // 后台办理没有用户信息，忽略办理权限校验
        bo.getVariables().put(FlowConstant.VAR_IGNORE, true);
        taskService.completeTask(bo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void startCompleteTask(RemoteStartProcess startProcess) {
        RemoteStartProcessReturn started = taskService.startWorkFlow(toStartBo(startProcess));
        CompleteTaskBo bo = new CompleteTaskBo();
        bo.setTaskId(started.getTaskId());
        // 申请人节点提交后进入下一节点，按站内信通知下一节点办理人
        bo.setMessageType(List.of(MessageTypeEnum.SYSTEM_MESSAGE.getCode()));
        bo.setVariables(startProcess.getVariables());
        bo.setHandler(startProcess.getHandler());
        taskService.completeTask(bo);
    }

    private StartProcessBo toStartBo(RemoteStartProcess request) {
        StartProcessBo bo = new StartProcessBo();
        bo.setBusinessId(request.getBusinessId());
        bo.setFlowCode(request.getFlowCode());
        bo.setHandler(request.getHandler());
        bo.setVariables(request.getVariables());
        FlowInstanceBizExt bizExt = new FlowInstanceBizExt();
        bizExt.setId(request.getBizExt().getId());
        bizExt.setInstanceId(request.getBizExt().getInstanceId());
        bizExt.setBusinessId(request.getBizExt().getBusinessId());
        bizExt.setBusinessCode(request.getBizExt().getBusinessCode());
        bizExt.setBusinessTitle(request.getBizExt().getBusinessTitle());
        bo.setBizExt(bizExt);
        return bo;
    }

    private List<FlowCopyBo> toCopyList(List<RemoteFlowCopy> flowCopyList) {
        if (flowCopyList == null) {
            return null;
        }
        return flowCopyList.stream().map(copy -> {
            FlowCopyBo bo = new FlowCopyBo();
            bo.setUserId(copy.getUserId());
            bo.setNickName(copy.getNickName());
            return bo;
        }).toList();
    }

}
