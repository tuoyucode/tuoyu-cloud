package org.tuoyu.workflow.liteflow.instance;

import org.dromara.warm.flow.core.entity.Definition;
import org.dromara.warm.flow.orm.entity.FlowDefinition;
import org.dromara.warm.flow.orm.entity.FlowHisTask;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.dromara.warm.flow.orm.mapper.FlowHisTaskMapper;
import org.dromara.warm.flow.orm.mapper.FlowInstanceMapper;
import org.dromara.warm.flow.orm.mapper.FlowTaskMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.workflow.domain.context.InstanceDeleteContext;
import org.tuoyu.workflow.handler.FlowProcessEventHandler;
import org.tuoyu.workflow.mapper.FlwInstanceBizExtMapper;
import org.tuoyu.workflow.support.LiteFlowNodes;
import org.tuoyu.workflow.support.ServiceFactory;
import org.tuoyu.workflow.support.Tables;
import org.tuoyu.workflow.support.WorkflowTestContext;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("删除流程实例链路的节点")
class InstanceDeleteComponentsContractTest {

    private WorkflowTestContext ctx;
    private FlowProcessEventHandler eventHandler;

    @BeforeAll
    static void tables() {
        Tables.register();
    }

    @BeforeEach
    void setUp() {
        ctx = WorkflowTestContext.open().loginAs(7L);
        eventHandler = mock(FlowProcessEventHandler.class);
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    private static FlowInstance instance(long id, String createBy) {
        FlowInstance instance = new FlowInstance();
        instance.setId(id);
        instance.setDefinitionId(10L);
        instance.setBusinessId("B" + id);
        instance.setCreateBy(createBy);
        return instance;
    }

    @Test
    @DisplayName("节点 ID 与上下文的三种构造方式")
    void nodeIdsAndContexts() {
        assertThat(LiteFlowNodes.nodeId(InstanceDeleteLoadComponent.class)).isEqualTo("instanceDeleteLoad");
        assertThat(LiteFlowNodes.nodeId(InstanceDeleteExistsComponent.class)).isEqualTo("instanceDeleteExists");
        assertThat(LiteFlowNodes.nodeId(InstanceDeleteEventComponent.class)).isEqualTo("instanceDeleteEvent");
        assertThat(LiteFlowNodes.nodeId(InstanceDeleteExecuteComponent.class)).isEqualTo("instanceDeleteExecute");

        InstanceDeleteContext byBusiness = InstanceDeleteContext.byBusinessIds(List.of("B1"));
        assertThat(byBusiness.getBusinessIds()).containsExactly("B1");
        assertThat(byBusiness.getInstanceIds()).isNull();
        assertThat(byBusiness.isHistory()).isFalse();
        InstanceDeleteContext byInstance = InstanceDeleteContext.byInstanceIds(List.of(1L));
        assertThat(byInstance.getInstanceIds()).containsExactly(1L);
        assertThat(byInstance.isHistory()).isFalse();
        InstanceDeleteContext history = InstanceDeleteContext.byHistoryInstanceIds(List.of(1L));
        assertThat(history.isHistory()).isTrue();
        assertThat(history.isResult()).isFalse();
    }

    @Test
    @DisplayName("加载：按业务 ID 时删除查到的实例；按实例 ID 时删除给定的 ID；没有实例时结果为 false")
    void load() throws Exception {
        FlowInstanceMapper mapper = mock(FlowInstanceMapper.class);
        InstanceDeleteLoadComponent node = ServiceFactory.create(InstanceDeleteLoadComponent.class, mapper);
        when(mapper.selectList(any())).thenReturn(List.of(instance(100L, "7")));
        InstanceDeleteContext byBusiness = InstanceDeleteContext.byBusinessIds(List.of("B100", "B999"));
        LiteFlowNodes.withContext(node, byBusiness).process();
        assertThat(byBusiness.getFlowInstances()).extracting(FlowInstance::getId).containsExactly(100L);
        assertThat(byBusiness.getDeleteInstanceIds()).containsExactly(100L);
        assertThat(LiteFlowNodes.withContext(new InstanceDeleteExistsComponent(), byBusiness).processBoolean()).isTrue();

        when(mapper.selectByIds(any())).thenReturn(List.of(instance(100L, "7")));
        InstanceDeleteContext byInstance = InstanceDeleteContext.byInstanceIds(List.of(100L, 101L));
        LiteFlowNodes.withContext(node, byInstance).process();
        assertThat(byInstance.getDeleteInstanceIds()).containsExactly(100L, 101L);

        when(mapper.selectList(any())).thenReturn(List.of());
        InstanceDeleteContext none = InstanceDeleteContext.byBusinessIds(List.of("B999"));
        LiteFlowNodes.withContext(node, none).process();
        assertThat(none.isResult()).isFalse();
        assertThat(none.getFlowInstances()).isNullOrEmpty();
        assertThat(LiteFlowNodes.withContext(new InstanceDeleteExistsComponent(), none).processBoolean()).isFalse();
    }

    @Test
    @DisplayName("删除事件：只有发起人与超级管理员能删除；全部通过校验后，为每个有流程定义的实例发布删除事件")
    void events() throws Exception {
        InstanceDeleteEventComponent node = ServiceFactory.create(InstanceDeleteEventComponent.class, ctx.defService, eventHandler);
        FlowDefinition definition = new FlowDefinition();
        definition.setId(10L);
        definition.setFlowCode("leave");
        when(ctx.defService.getByIds(any())).thenReturn(List.<Definition>of(definition));

        InstanceDeleteContext mixed = InstanceDeleteContext.byInstanceIds(List.of(100L, 101L));
        mixed.setFlowInstances(new ArrayList<>(List.of(instance(100L, "7"), instance(101L, "3"))));
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, mixed).process())
            .isInstanceOf(ServiceException.class).hasMessage("权限不足，无法删除流程实例信息!");
        verify(eventHandler, never()).processDeleteHandler(anyString(), anyString());

        InstanceDeleteContext own = InstanceDeleteContext.byInstanceIds(List.of(100L));
        FlowInstance orphan = instance(102L, "7");
        orphan.setDefinitionId(99L);
        own.setFlowInstances(new ArrayList<>(List.of(instance(100L, "7"), orphan)));
        LiteFlowNodes.withContext(node, own).process();
        verify(eventHandler).processDeleteHandler("leave", "B100");
        verify(eventHandler, never()).processDeleteHandler("leave", "B102");

        ctx.loginAsSuperAdmin();
        LiteFlowNodes.withContext(node, mixed).process();
        verify(eventHandler).processDeleteHandler("leave", "B101");
    }

    @Test
    @DisplayName("删除事件：有 workflow:instance:remove 权限的用户可以删除任何人的实例")
    void removePermissionAllowsOthers() throws Exception {
        InstanceDeleteEventComponent node = ServiceFactory.create(InstanceDeleteEventComponent.class, ctx.defService, eventHandler);
        FlowDefinition definition = new FlowDefinition();
        definition.setId(10L);
        definition.setFlowCode("leave");
        when(ctx.defService.getByIds(any())).thenReturn(List.<Definition>of(definition));
        ctx.grant("workflow:instance:remove");
        InstanceDeleteContext context = InstanceDeleteContext.byInstanceIds(List.of(101L));
        context.setFlowInstances(new ArrayList<>(List.of(instance(101L, "3"), instance(102L, null))));

        LiteFlowNodes.withContext(node, context).process();

        verify(eventHandler).processDeleteHandler("leave", "B101");
        verify(eventHandler).processDeleteHandler("leave", "B102");
    }

    @Test
    @DisplayName("删除事件：没有登录用户时拒绝")
    void eventsWithoutUser() {
        InstanceDeleteEventComponent node = ServiceFactory.create(InstanceDeleteEventComponent.class, ctx.defService, eventHandler);
        ctx.logout();
        InstanceDeleteContext context = InstanceDeleteContext.byInstanceIds(List.of(100L));
        context.setFlowInstances(new ArrayList<>(List.of(instance(100L, "7"))));
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, context).process())
            .isInstanceOf(ServiceException.class).hasMessage("权限不足，无法删除流程实例信息!");
        verify(eventHandler, never()).processDeleteHandler(anyString(), anyString());
    }

    @Test
    @DisplayName("删除事件：实例没有发起人时，普通用户不能删除（拒绝而不是空指针）")
    void eventsWithoutInitiator() {
        InstanceDeleteEventComponent node = ServiceFactory.create(InstanceDeleteEventComponent.class, ctx.defService, eventHandler);
        InstanceDeleteContext context = InstanceDeleteContext.byInstanceIds(List.of(100L));
        context.setFlowInstances(new ArrayList<>(List.of(instance(100L, null))));
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, context).process())
            .isInstanceOf(ServiceException.class).hasMessage("权限不足，无法删除流程实例信息!");
    }

    private InstanceDeleteExecuteComponent executeNode(FlowHisTaskMapper hisTaskMapper, FlowTaskMapper taskMapper,
                                                       FlwInstanceBizExtMapper bizExtMapper) {
        return ServiceFactory.create(InstanceDeleteExecuteComponent.class, ctx.insService, hisTaskMapper, taskMapper, bizExtMapper);
    }

    @Test
    @DisplayName("执行（运行中的实例）：删除抄送人关联，由流程引擎删除实例，结果为引擎的返回值")
    void executeRunning() throws Exception {
        FlowHisTaskMapper hisTaskMapper = mock(FlowHisTaskMapper.class);
        FlowTaskMapper taskMapper = mock(FlowTaskMapper.class);
        FlowHisTask copy = new FlowHisTask();
        copy.setTaskId(55L);
        FlowHisTask copyAgain = new FlowHisTask();
        copyAgain.setTaskId(55L);
        when(hisTaskMapper.selectList(any())).thenReturn(List.of(copy, copyAgain, new FlowHisTask()));
        when(ctx.insService.remove(anyList())).thenReturn(true);
        InstanceDeleteContext context = InstanceDeleteContext.byInstanceIds(List.of(100L));
        context.setDeleteInstanceIds(List.of(100L));

        LiteFlowNodes.withContext(executeNode(hisTaskMapper, taskMapper, mock(FlwInstanceBizExtMapper.class)), context).process();

        verify(ctx.userService).deleteByTaskIds(List.of(55L));
        verify(ctx.insService).remove(List.of(100L));
        assertThat(context.isResult()).isTrue();
        verify(ctx.taskService, never()).deleteByInsIds(any());
    }

    @Test
    @DisplayName("执行（已结束的实例）：删除任务的办理人、任务、历史任务与实例，结果为 true")
    void executeHistory() throws Exception {
        FlowHisTaskMapper hisTaskMapper = mock(FlowHisTaskMapper.class);
        FlowTaskMapper taskMapper = mock(FlowTaskMapper.class);
        when(hisTaskMapper.selectList(any())).thenReturn(List.of());
        FlowTask task = new FlowTask();
        task.setId(9L);
        when(taskMapper.selectList(any())).thenReturn(List.of(task));
        InstanceDeleteContext context = InstanceDeleteContext.byHistoryInstanceIds(List.of(100L));
        context.setDeleteInstanceIds(List.of(100L));

        LiteFlowNodes.withContext(executeNode(hisTaskMapper, taskMapper, mock(FlwInstanceBizExtMapper.class)), context).process();

        verify(ctx.userService).deleteByTaskIds(List.of(9L));
        verify(ctx.taskService).deleteByInsIds(List.of(100L));
        verify(ctx.hisTaskService).deleteByInsIds(List.of(100L));
        verify(ctx.insService).removeByIds(List.of(100L));
        assertThat(context.isResult()).isTrue();
    }

    @Test
    @DisplayName("执行：同时删除这些实例的业务扩展信息（业务与流程的关联）")
    void executeDeletesBizExt() throws Exception {
        FlowHisTaskMapper hisTaskMapper = mock(FlowHisTaskMapper.class);
        when(hisTaskMapper.selectList(any())).thenReturn(List.of());
        when(ctx.insService.remove(anyList())).thenReturn(true);
        FlwInstanceBizExtMapper bizExtMapper = mock(FlwInstanceBizExtMapper.class);
        InstanceDeleteContext context = InstanceDeleteContext.byInstanceIds(List.of(100L));
        context.setDeleteInstanceIds(List.of(100L));

        LiteFlowNodes.withContext(executeNode(hisTaskMapper, mock(FlowTaskMapper.class), bizExtMapper), context).process();

        verify(bizExtMapper).deleteByInstIds(List.of(100L));
    }

}
