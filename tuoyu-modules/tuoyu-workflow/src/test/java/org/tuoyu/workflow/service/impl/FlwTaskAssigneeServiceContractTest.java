package org.tuoyu.workflow.service.impl;

import org.dromara.warm.flow.ui.dto.HandlerQuery;
import org.dromara.warm.flow.ui.vo.HandlerFeedBackVo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.tuoyu.system.api.RemoteDeptService;
import org.tuoyu.system.api.RemotePostService;
import org.tuoyu.system.api.RemoteRoleService;
import org.tuoyu.system.api.RemoteTaskAssigneeService;
import org.tuoyu.system.api.RemoteUserService;
import org.tuoyu.system.api.domain.bo.RemoteTaskAssigneeBo;
import org.tuoyu.system.api.domain.vo.RemoteTaskAssigneeVo;
import org.tuoyu.system.api.domain.vo.RemoteUserVo;
import org.tuoyu.workflow.service.IFlwSpelService;
import org.tuoyu.workflow.support.ServiceFactory;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("流程设计器选择办理人与办理人解析")
class FlwTaskAssigneeServiceContractTest {

    private RemoteTaskAssigneeService remoteTaskAssigneeService;
    private RemoteUserService userService;
    private RemoteDeptService deptService;
    private RemoteRoleService roleService;
    private RemotePostService postService;
    private IFlwSpelService spelService;
    private FlwTaskAssigneeServiceImpl service;

    @BeforeEach
    void setUp() {
        remoteTaskAssigneeService = mock(RemoteTaskAssigneeService.class);
        userService = mock(RemoteUserService.class);
        deptService = mock(RemoteDeptService.class);
        roleService = mock(RemoteRoleService.class);
        postService = mock(RemotePostService.class);
        spelService = mock(IFlwSpelService.class);
        service = ServiceFactory.create(FlwTaskAssigneeServiceImpl.class, remoteTaskAssigneeService, userService,
            deptService, roleService, postService, spelService);
    }

    private static RemoteUserVo user(long id) {
        RemoteUserVo vo = new RemoteUserVo();
        vo.setUserId(id);
        return vo;
    }

    @Test
    @DisplayName("办理人类型页签")
    void handlerTypes() {
        assertThat(service.getHandlerType()).containsExactly("用户", "角色", "部门", "岗位", "SpEL表达式");
    }

    @Test
    @DisplayName("设计器的 pageNum 转为远程查询的 page，查询条件原样传递")
    void handlerSelectPassesPaging() {
        RemoteTaskAssigneeVo empty = new RemoteTaskAssigneeVo();
        empty.setList(List.of());
        when(remoteTaskAssigneeService.selectRolesByTaskAssigneeList(any())).thenReturn(empty);
        HandlerQuery query = new HandlerQuery();
        query.setHandlerType("角色");
        query.setHandlerCode("common");
        query.setPageNum(3);
        query.setPageSize(20);

        service.getHandlerSelect(query);

        ArgumentCaptor<RemoteTaskAssigneeBo> captor = ArgumentCaptor.forClass(RemoteTaskAssigneeBo.class);
        verify(remoteTaskAssigneeService).selectRolesByTaskAssigneeList(captor.capture());
        assertThat(captor.getValue().getPage()).isEqualTo(3);
        assertThat(captor.getValue().getPageSize()).isEqualTo(20);
        assertThat(captor.getValue().getHandlerCode()).isEqualTo("common");
        verify(deptService, never()).selectDeptsByList();
    }

    @Test
    @DisplayName("选择用户：存储标识不带前缀，名称为空时显示“无”，没有分组时为“默认分组”；同时给出部门树")
    void handlerSelectUsers() {
        RemoteTaskAssigneeVo page = new RemoteTaskAssigneeVo(1L, List.of(
            new RemoteTaskAssigneeVo.TaskHandler("5", "zhang", "", null, null)));
        when(remoteTaskAssigneeService.selectUsersByTaskAssigneeList(any())).thenReturn(page);
        HandlerQuery query = new HandlerQuery();
        query.setHandlerType("用户");
        query.setPageNum(1);
        query.setPageSize(10);

        var result = service.getHandlerSelect(query);

        verify(deptService).selectDeptsByList();
        assertThat(result.getHandlerAuths().getRows()).hasSize(1);
        var auth = result.getHandlerAuths().getRows().getFirst();
        assertThat(auth.getStorageId()).isEqualTo("5");
        assertThat(auth.getHandlerCode()).isEqualTo("zhang");
        assertThat(auth.getHandlerName()).isEqualTo("无");
        assertThat(auth.getGroupName()).isEqualTo("默认分组");
    }

    @Test
    @DisplayName("选择角色：存储标识带 role: 前缀")
    void handlerSelectRoles() {
        RemoteTaskAssigneeVo page = new RemoteTaskAssigneeVo(1L, List.of(
            new RemoteTaskAssigneeVo.TaskHandler("3", "manager", "经理", "", null)));
        when(remoteTaskAssigneeService.selectRolesByTaskAssigneeList(any())).thenReturn(page);
        HandlerQuery query = new HandlerQuery();
        query.setHandlerType("角色");
        query.setPageNum(1);
        query.setPageSize(10);

        var auth = service.getHandlerSelect(query).getHandlerAuths().getRows().getFirst();

        assertThat(auth.getStorageId()).isEqualTo("role:3");
        assertThat(auth.getHandlerName()).isEqualTo("经理");
    }

    @Test
    @DisplayName("按存储标识取用户：按前缀分类查询、合并去重，非法与表达式标识跳过")
    void fetchUsers() {
        RemoteUserVo u1 = user(1L);
        RemoteUserVo u2 = user(2L);
        when(userService.selectListByIds(List.of(1L))).thenReturn(List.of(u1));
        when(userService.selectUsersByRoleIds(List.of(3L))).thenReturn(List.of(u1, u2));
        when(userService.selectUsersByDeptIds(List.of(4L))).thenReturn(List.of(u2));
        when(userService.selectUsersByPostIds(List.of(5L))).thenReturn(List.of());

        List<RemoteUserVo> users = service.fetchUsersByStorageIds("1,role:3,dept:4,post:5,group:9,${initiator},");

        assertThat(users).extracting(RemoteUserVo::getUserId).containsExactlyInAnyOrder(1L, 2L);
        assertThat(service.fetchUsersByStorageIds("")).isEmpty();
        assertThat(service.fetchUsersByStorageIds(null)).isEmpty();
    }

    @Test
    @DisplayName("办理人名称回显：保持传入顺序，按类型查名称，无法识别的标识名称为 null")
    void feedback() {
        when(userService.selectUserNicksByIds(List.of(1L))).thenReturn(Map.of(1L, "张三"));
        when(roleService.selectRoleNamesByIds(List.of(3L))).thenReturn(Map.of(3L, "经理"));
        when(deptService.selectDeptNamesByIds(anyCollection())).thenReturn(Map.of());
        when(spelService.selectRemarksBySpels(List.of("${initiator}"))).thenReturn(Map.of("${initiator}", "流程发起人"));

        List<HandlerFeedBackVo> result = service.handlerFeedback(List.of("role:3", "1", "${initiator}", "dept:4", "group:1"));

        assertThat(result).extracting(HandlerFeedBackVo::getStorageId)
            .containsExactly("role:3", "1", "${initiator}", "dept:4", "group:1");
        assertThat(result).extracting(HandlerFeedBackVo::getHandlerName)
            .containsExactly("经理", "张三", "流程发起人", null, null);
        assertThat(service.handlerFeedback(List.of())).isEmpty();
    }

}
