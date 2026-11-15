package org.tuoyu.workflow.handler;

import org.dromara.warm.flow.core.exception.FlowException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.tuoyu.common.core.domain.ApiResult;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.system.api.RemoteDeptService;
import org.tuoyu.system.api.domain.vo.RemoteUserVo;
import org.tuoyu.workflow.rule.SpelRuleComponent;
import org.tuoyu.workflow.service.IFlwTaskAssigneeService;
import org.tuoyu.workflow.support.ServiceFactory;
import org.tuoyu.workflow.support.WorkflowTestContext;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("办理人权限处理器、部门负责人规则、流程引擎异常")
class WorkflowHandlersContractTest {

    private WorkflowTestContext ctx;

    @BeforeEach
    void setUp() {
        ctx = WorkflowTestContext.open();
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    @Test
    @DisplayName("当前用户的权限标识与办理人都是用户 ID 字符串；没有用户时为 null")
    void permissionsAndHandler() {
        WorkflowPermissionHandler handler = ServiceFactory.create(WorkflowPermissionHandler.class, mock(IFlwTaskAssigneeService.class));
        ctx.loginAs(7L);
        assertThat(handler.permissions()).containsExactly("7");
        assertThat(handler.getHandler()).isEqualTo("7");
        ctx.logout();
        assertThat(handler.getHandler()).isNull();
    }

    @Test
    @DisplayName("设计器配置的办理人（用户、角色、部门等）转换为用户 ID；为空时原样返回")
    void convertPermissions() {
        IFlwTaskAssigneeService assigneeService = mock(IFlwTaskAssigneeService.class);
        WorkflowPermissionHandler handler = ServiceFactory.create(WorkflowPermissionHandler.class, assigneeService);
        RemoteUserVo u1 = new RemoteUserVo();
        u1.setUserId(1L);
        RemoteUserVo u2 = new RemoteUserVo();
        u2.setUserId(2L);
        when(assigneeService.fetchUsersByStorageIds("role:3,2")).thenReturn(List.of(u1, u2));

        assertThat(handler.convertPermissions(List.of("role:3", "2"))).containsExactly("1", "2");
        assertThat(handler.convertPermissions(List.of())).isEmpty();
        assertThat(handler.convertPermissions(null)).isNull();
        verify(assigneeService, never()).fetchUsersByStorageIds("");
    }

    @Test
    @DisplayName("部门负责人：部门没有负责人时拒绝并说明原因")
    void deptLeader() {
        RemoteDeptService deptService = mock(RemoteDeptService.class);
        SpelRuleComponent rule = ServiceFactory.create(SpelRuleComponent.class, deptService);
        when(deptService.selectDeptLeaderById(10L)).thenReturn(5L);
        when(deptService.selectDeptLeaderById(11L)).thenReturn(null);
        assertThat(rule.selectDeptLeaderById(10L)).isEqualTo(5L);
        assertThatThrownBy(() -> rule.selectDeptLeaderById(11L))
            .isInstanceOf(ServiceException.class).hasMessage("当前部门未设置负责人，请联系管理员操作。");
    }

    @Test
    @DisplayName("流程引擎拒绝的操作按业务异常返回 400，消息为引擎的提示")
    void flowException() {
        FlowExceptionHandler handler = new FlowExceptionHandler();
        ResponseEntity<ApiResult<Void>> response = handler.handleFlowException(new FlowException("流程已结束"),
            new MockHttpServletRequest("POST", "/task/completeTask"));
        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMessage()).isEqualTo("流程已结束");
    }

}
