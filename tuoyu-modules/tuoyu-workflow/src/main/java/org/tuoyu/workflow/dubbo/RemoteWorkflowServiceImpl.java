package org.tuoyu.workflow.dubbo;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.tuoyu.workflow.api.RemoteWorkflowService;
import org.tuoyu.workflow.api.domain.RemoteCompleteTask;
import org.tuoyu.workflow.api.domain.RemoteStartProcess;
import org.tuoyu.workflow.api.domain.RemoteStartProcessReturn;
import org.tuoyu.workflow.service.WorkflowService;

import java.util.List;
import java.util.Map;

/**
 * 通用工作流服务的跨模块提供方：微服务方式下由框架统一导出为 Dubbo 服务，
 * 单体方式下业务模块注入本地调用代理，方法都原样转交 {@link WorkflowService}。
 * 不加装配开关：跨模块契约在本模块中必须有唯一的实现，单体组装检查按组件扫描核对实现唯一
 *
 * @author tuoyu
 */
@RequiredArgsConstructor
@Service
public class RemoteWorkflowServiceImpl implements RemoteWorkflowService {

    private final WorkflowService workflowService;

    @Override
    public boolean deleteInstance(List<String> businessIds) {
        return workflowService.deleteInstance(businessIds);
    }

    @Override
    public String getBusinessStatusByTaskId(Long taskId) {
        return workflowService.getBusinessStatusByTaskId(taskId);
    }

    @Override
    public String getBusinessStatus(String businessId) {
        return workflowService.getBusinessStatus(businessId);
    }

    @Override
    public void setVariable(Long instanceId, Map<String, Object> variable) {
        workflowService.setVariable(instanceId, variable);
    }

    @Override
    public Map<String, Object> instanceVariable(Long instanceId) {
        return workflowService.instanceVariable(instanceId);
    }

    @Override
    public Long getInstanceIdByBusinessId(String businessId) {
        return workflowService.getInstanceIdByBusinessId(businessId);
    }

    @Override
    public void checkReadAccess(String businessId) {
        workflowService.checkReadAccess(businessId);
    }

    @Override
    public RemoteStartProcessReturn startWorkFlow(RemoteStartProcess startProcess) {
        return workflowService.startWorkFlow(startProcess);
    }

    @Override
    public void completeTask(RemoteCompleteTask completeTask) {
        workflowService.completeTask(completeTask);
    }

    @Override
    public void completeTask(Long taskId, String message) {
        workflowService.completeTask(taskId, message);
    }

    @Override
    public void startCompleteTask(RemoteStartProcess startProcess) {
        workflowService.startCompleteTask(startProcess);
    }

}
