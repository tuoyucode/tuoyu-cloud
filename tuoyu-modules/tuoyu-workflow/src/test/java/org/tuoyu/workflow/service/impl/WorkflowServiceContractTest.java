package org.tuoyu.workflow.service.impl;

import cn.dev33.satoken.exception.NotPermissionException;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.tuoyu.common.core.constant.HttpStatus;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.workflow.api.RemoteWorkflowService;
import org.tuoyu.workflow.api.domain.RemoteCompleteTask;
import org.tuoyu.workflow.api.domain.RemoteFlowCopy;
import org.tuoyu.workflow.api.domain.RemoteStartProcess;
import org.tuoyu.workflow.api.domain.RemoteStartProcessReturn;
import org.tuoyu.workflow.domain.bo.CompleteTaskBo;
import org.tuoyu.workflow.domain.bo.StartProcessBo;
import org.tuoyu.workflow.dubbo.RemoteWorkflowServiceImpl;
import org.tuoyu.workflow.service.IFlwInstanceService;
import org.tuoyu.workflow.service.IFlwTaskService;
import org.tuoyu.workflow.service.WorkflowService;
import org.tuoyu.workflow.support.ServiceFactory;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("通用工作流服务与跨模块提供方（业务模块按这些方法发起、办理审批）")
class WorkflowServiceContractTest {

    private IFlwInstanceService instanceService;
    private IFlwTaskService taskService;
    private WorkflowServiceImpl service;

    @BeforeEach
    void setUp() {
        instanceService = mock(IFlwInstanceService.class);
        taskService = mock(IFlwTaskService.class);
        service = ServiceFactory.create(WorkflowServiceImpl.class, instanceService, taskService);
        FlowInstance instance = new FlowInstance();
        instance.setId(100L);
        instance.setFlowStatus("waiting");
        when(instanceService.selectInstByBusinessId("123-2")).thenReturn(instance);
    }

    @Test
    @DisplayName("查看校验：流程参与人通过")
    void participantCanRead() {
        assertThatCode(() -> service.checkReadAccess("123-2")).doesNotThrowAnyException();
        verify(instanceService).checkInstanceReadAccess(100L);
    }

    @Test
    @DisplayName("查看校验：与流程无关的人得到带 403 的业务异常（跨服务时错误码原样传回）")
    void outsiderIsForbidden() {
        doThrow(new NotPermissionException("无权查看该流程")).when(instanceService).checkInstanceReadAccess(100L);
        ServiceException e = catchThrowableOfType(ServiceException.class, () -> service.checkReadAccess("123-2"));
        assertThat(e).isNotNull();
        assertThat(e.getCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(e.getMessage()).isEqualTo("无权查看该流程");
    }

    @Test
    @DisplayName("查看校验：没有对应的流程实例或业务 ID 为空时得到带 404 的业务异常，不做读取校验")
    void missingInstanceIsNotFound() {
        for (String businessId : new String[]{"999", " ", null}) {
            ServiceException e = catchThrowableOfType(ServiceException.class, () -> service.checkReadAccess(businessId));
            assertThat(e).as("业务 ID：%s", businessId).isNotNull();
            assertThat(e.getCode()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(e.getMessage()).isEqualTo("流程实例不存在");
        }
        verify(instanceService, never()).checkInstanceReadAccess(anyLong());
    }

    @Test
    @DisplayName("状态与实例 ID：没有实例时状态为空串、实例 ID 为 null")
    void statusAndInstanceId() {
        assertThat(service.getBusinessStatus("123-2")).isEqualTo("waiting");
        assertThat(service.getBusinessStatus("999")).isEmpty();
        assertThat(service.getInstanceIdByBusinessId("123-2")).isEqualTo(100L);
        assertThat(service.getInstanceIdByBusinessId("999")).isNull();
        FlowInstance byTask = new FlowInstance();
        byTask.setFlowStatus("back");
        when(instanceService.selectByTaskId(9L)).thenReturn(byTask);
        assertThat(service.getBusinessStatusByTaskId(9L)).isEqualTo("back");
        assertThat(service.getBusinessStatusByTaskId(10L)).isEmpty();
    }

    @Test
    @DisplayName("删除实例、读写变量：交给流程实例服务")
    void delegates() {
        when(instanceService.deleteByBusinessIds(List.of("123-2"))).thenReturn(true);
        assertThat(service.deleteInstance(List.of("123-2"))).isTrue();
        assertThat(service.deleteInstance(List.of("999"))).isFalse();
        service.setVariable(100L, Map.of("days", 3));
        verify(instanceService).setVariable(100L, Map.of("days", 3));
        when(instanceService.instanceVariable(100L)).thenReturn(Map.of("variable", "{}"));
        assertThat(service.instanceVariable(100L)).containsEntry("variable", "{}");
    }

    @Test
    @DisplayName("启动：按同名字段转换请求（含业务扩展），返回实例与任务")
    void start() {
        RemoteStartProcessReturn result = new RemoteStartProcessReturn();
        result.setTaskId(9L);
        when(taskService.startWorkFlow(any())).thenReturn(result);
        RemoteStartProcess remote = new RemoteStartProcess();
        remote.setBusinessId("B1");
        remote.setFlowCode("leave");
        remote.setHandler("7");
        remote.getVariables().put("days", 3);
        remote.getBizExt().setBusinessCode("QJ-001");
        remote.getBizExt().setBusinessTitle("请假");

        assertThat(service.startWorkFlow(remote)).isSameAs(result);

        ArgumentCaptor<StartProcessBo> bo = ArgumentCaptor.forClass(StartProcessBo.class);
        verify(taskService).startWorkFlow(bo.capture());
        assertThat(bo.getValue().getBusinessId()).isEqualTo("B1");
        assertThat(bo.getValue().getFlowCode()).isEqualTo("leave");
        assertThat(bo.getValue().getHandler()).isEqualTo("7");
        assertThat(bo.getValue().getVariables()).containsEntry("days", 3);
        assertThat(bo.getValue().getBizExt().getBusinessCode()).isEqualTo("QJ-001");
        assertThat(bo.getValue().getBizExt().getBusinessTitle()).isEqualTo("请假");
    }

    @Test
    @DisplayName("办理：按同名字段转换请求（含抄送人）；只给任务与意见时忽略办理权限（后台办理）")
    void complete() {
        RemoteCompleteTask remote = new RemoteCompleteTask();
        remote.setTaskId(9L);
        remote.setMessage("同意");
        remote.setMessageType(List.of("1"));
        remote.setNotice("请处理");
        remote.setHandler("7");
        remote.setFileId("11");
        RemoteFlowCopy copy = new RemoteFlowCopy();
        copy.setUserId(5L);
        copy.setNickName("张三");
        remote.setFlowCopyList(List.of(copy));
        remote.getVariables().put("amount", 10);
        service.completeTask(remote);
        ArgumentCaptor<CompleteTaskBo> bo = ArgumentCaptor.forClass(CompleteTaskBo.class);
        verify(taskService).completeTask(bo.capture());
        CompleteTaskBo value = bo.getValue();
        assertThat(value.getTaskId()).isEqualTo(9L);
        assertThat(value.getMessage()).isEqualTo("同意");
        assertThat(value.getMessageType()).containsExactly("1");
        assertThat(value.getNotice()).isEqualTo("请处理");
        assertThat(value.getHandler()).isEqualTo("7");
        assertThat(value.getFileId()).isEqualTo("11");
        assertThat(value.getFlowCopyList()).singleElement().satisfies(c -> {
            assertThat(c.getUserId()).isEqualTo(5L);
            assertThat(c.getNickName()).isEqualTo("张三");
        });
        assertThat(value.getVariables()).containsEntry("amount", 10).doesNotContainKey("ignore");

        IFlwTaskService other = mock(IFlwTaskService.class);
        WorkflowServiceImpl background = ServiceFactory.create(WorkflowServiceImpl.class, instanceService, other);
        background.completeTask(9L, "系统通过");
        verify(other).completeTask(bo.capture());
        assertThat(bo.getValue().getTaskId()).isEqualTo(9L);
        assertThat(bo.getValue().getMessage()).isEqualTo("系统通过");
        assertThat(bo.getValue().getVariables()).containsEntry("ignore", true);
    }

    @Test
    @DisplayName("启动并提交：先启动，再以站内信通知办理启动返回的申请人任务，变量与办理人沿用请求")
    void startAndComplete() {
        RemoteStartProcessReturn result = new RemoteStartProcessReturn();
        result.setProcessInstanceId(100L);
        result.setTaskId(9L);
        when(taskService.startWorkFlow(any())).thenReturn(result);
        RemoteStartProcess remote = new RemoteStartProcess();
        remote.setBusinessId("B1");
        remote.setFlowCode("leave");
        remote.setHandler("7");
        remote.getVariables().put("days", 3);
        remote.getBizExt().setBusinessTitle("请假");

        service.startCompleteTask(remote);

        InOrder order = inOrder(taskService);
        ArgumentCaptor<StartProcessBo> start = ArgumentCaptor.forClass(StartProcessBo.class);
        order.verify(taskService).startWorkFlow(start.capture());
        ArgumentCaptor<CompleteTaskBo> complete = ArgumentCaptor.forClass(CompleteTaskBo.class);
        order.verify(taskService).completeTask(complete.capture());
        assertThat(start.getValue().getBizExt().getBusinessTitle()).isEqualTo("请假");
        assertThat(start.getValue().getBusinessId()).isEqualTo("B1");
        assertThat(complete.getValue().getTaskId()).isEqualTo(9L);
        assertThat(complete.getValue().getMessageType()).containsExactly("1");
        assertThat(complete.getValue().getHandler()).isEqualTo("7");
        assertThat(complete.getValue().getVariables()).containsEntry("days", 3).doesNotContainKey("ignore");
    }

    @Test
    @DisplayName("跨模块提供方：每个方法原样交给通用工作流服务")
    void remoteProvider() {
        WorkflowService workflowService = mock(WorkflowService.class);
        RemoteWorkflowService remote = ServiceFactory.create(RemoteWorkflowServiceImpl.class, workflowService);
        when(workflowService.deleteInstance(List.of("B1"))).thenReturn(true);
        when(workflowService.getBusinessStatus("B1")).thenReturn("waiting");
        when(workflowService.getBusinessStatusByTaskId(9L)).thenReturn("back");
        when(workflowService.getInstanceIdByBusinessId("B1")).thenReturn(100L);
        when(workflowService.instanceVariable(100L)).thenReturn(Map.of("variable", "{}"));
        RemoteStartProcessReturn started = new RemoteStartProcessReturn();
        RemoteStartProcess start = new RemoteStartProcess();
        when(workflowService.startWorkFlow(start)).thenReturn(started);

        assertThat(remote.deleteInstance(List.of("B1"))).isTrue();
        assertThat(remote.getBusinessStatus("B1")).isEqualTo("waiting");
        assertThat(remote.getBusinessStatusByTaskId(9L)).isEqualTo("back");
        assertThat(remote.getInstanceIdByBusinessId("B1")).isEqualTo(100L);
        assertThat(remote.instanceVariable(100L)).containsEntry("variable", "{}");
        assertThat(remote.startWorkFlow(start)).isSameAs(started);
        remote.setVariable(100L, Map.of("a", 1));
        remote.checkReadAccess("B1");
        RemoteCompleteTask complete = new RemoteCompleteTask();
        remote.completeTask(complete);
        remote.completeTask(9L, "同意");
        remote.startCompleteTask(start);

        verify(workflowService).setVariable(100L, Map.of("a", 1));
        verify(workflowService).checkReadAccess("B1");
        verify(workflowService).completeTask(complete);
        verify(workflowService).completeTask(9L, "同意");
        verify(workflowService).startCompleteTask(start);
    }

}
