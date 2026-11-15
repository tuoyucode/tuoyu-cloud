package org.tuoyu.workflow.liteflow.start;

import org.dromara.warm.flow.core.dto.FlowParams;
import org.dromara.warm.flow.core.entity.Task;
import org.dromara.warm.flow.orm.entity.FlowDefinition;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.dromara.warm.flow.orm.mapper.FlowInstanceMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.workflow.domain.FlowInstanceBizExt;
import org.tuoyu.workflow.domain.bo.StartProcessBo;
import org.tuoyu.workflow.domain.context.StartProcessContext;
import org.tuoyu.workflow.mapper.FlwInstanceBizExtMapper;
import org.tuoyu.workflow.support.LiteFlowNodes;
import org.tuoyu.workflow.support.ServiceFactory;
import org.tuoyu.workflow.support.Tables;
import org.tuoyu.workflow.support.WorkflowTestContext;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("启动流程链路的节点")
class StartComponentsContractTest {

    private WorkflowTestContext ctx;
    private FlwInstanceBizExtMapper bizExtMapper;

    @BeforeAll
    static void tables() {
        Tables.register();
    }

    @BeforeEach
    void setUp() {
        ctx = WorkflowTestContext.open().loginAs(7L);
        bizExtMapper = mock(FlwInstanceBizExtMapper.class);
        FlowDefinition leave = new FlowDefinition();
        leave.setId(10L);
        leave.setFlowCode("leave");
        when(ctx.defService.getById(10L)).thenReturn(leave);
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    private static StartProcessBo bo(String businessId) {
        StartProcessBo bo = new StartProcessBo();
        bo.setBusinessId(businessId);
        bo.setFlowCode("leave");
        bo.setHandler("7");
        bo.getVariables().put("days", 3);
        return bo;
    }

    private static FlowTask task(long id, long instanceId) {
        FlowTask task = new FlowTask();
        task.setId(id);
        task.setInstanceId(instanceId);
        return task;
    }

    private static FlowInstance instance(long id, String status, String createBy) {
        FlowInstance instance = new FlowInstance();
        instance.setId(id);
        instance.setBusinessId("B1");
        instance.setDefinitionId(10L);
        instance.setFlowStatus(status);
        instance.setCreateBy(createBy);
        return instance;
    }

    @Test
    @DisplayName("节点 ID 与类型")
    void nodeIds() {
        assertThat(LiteFlowNodes.nodeId(StartPrepareRequestComponent.class)).isEqualTo("startPrepareRequest");
        assertThat(LiteFlowNodes.nodeId(StartExistsComponent.class)).isEqualTo("startExists");
        assertThat(LiteFlowNodes.nodeId(StartResumeComponent.class)).isEqualTo("startResume");
        assertThat(LiteFlowNodes.nodeId(StartPrepareInstanceComponent.class)).isEqualTo("startPrepareInstance");
        assertThat(LiteFlowNodes.nodeId(StartExecuteComponent.class)).isEqualTo("startExecute");
        assertThat(com.yomahub.liteflow.core.NodeBooleanComponent.class).isAssignableFrom(StartExistsComponent.class);
    }

    @Test
    @DisplayName("准备请求：业务 ID 为空时拒绝；放入发起人、发起人部门、业务 ID 变量；按业务 ID 查已有实例")
    void prepareRequest() throws Exception {
        FlowInstanceMapper instanceMapper = mock(FlowInstanceMapper.class);
        StartPrepareRequestComponent node = ServiceFactory.create(StartPrepareRequestComponent.class, instanceMapper);
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, new StartProcessContext(bo(" "))).process())
            .isInstanceOf(ServiceException.class).hasMessage("启动工作流时必须包含业务ID");

        StartProcessBo bo = bo("B1");
        StartProcessContext context = new StartProcessContext(bo);
        LiteFlowNodes.withContext(node, context).process();
        assertThat(context.getBusinessId()).isEqualTo("B1");
        assertThat(context.getVariables()).isSameAs(bo.getVariables())
            .containsEntry("initiator", "7").containsEntry("initiatorDeptId", 107L).containsEntry("businessId", "B1")
            .containsEntry("days", 3);
        assertThat(context.getBizExt()).isSameAs(bo.getBizExt());
        assertThat(context.getExistingInstance()).isNull();
        assertThat(LiteFlowNodes.withContext(new StartExistsComponent(), context).processBoolean()).isFalse();

        FlowInstance existing = instance(100L, "back", "7");
        when(instanceMapper.selectOne(any())).thenReturn(existing);
        StartProcessContext again = new StartProcessContext(bo("B1"));
        LiteFlowNodes.withContext(node, again).process();
        assertThat(again.getExistingInstance()).isSameAs(existing);
        assertThat(LiteFlowNodes.withContext(new StartExistsComponent(), again).processBoolean()).isTrue();
    }

    @Test
    @DisplayName("准备实例：流程未发布时拒绝；自动审批取流程定义扩展中的 autoPass；没有业务编码时生成一个并写回业务扩展")
    void prepareInstance() throws Exception {
        StartPrepareInstanceComponent node = new StartPrepareInstanceComponent();
        StartProcessContext context = new StartProcessContext(bo("B1"));
        context.setVariables(context.getStartProcessBo().getVariables());
        context.setBizExt(context.getStartProcessBo().getBizExt());
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, context).process())
            .isInstanceOf(ServiceException.class).hasMessage("流程【leave】未发布，请先在流程设计器中发布流程定义");

        FlowDefinition definition = new FlowDefinition();
        definition.setId(10L);
        definition.setExt("{\"autoPass\":true}");
        when(ctx.defService.getPublishByFlowCode("leave")).thenReturn(definition);
        LiteFlowNodes.withContext(node, context).process();
        assertThat(context.getDefinition()).isSameAs(definition);
        assertThat(context.getVariables()).containsEntry("autoPass", true);
        String code = context.getBizExt().getBusinessCode();
        assertThat(code).isNotBlank().matches("\\d+");
        assertThat(context.getVariables()).containsEntry("businessCode", code);

        definition.setExt(null);
        StartProcessContext withCode = new StartProcessContext(bo("B2"));
        withCode.setVariables(withCode.getStartProcessBo().getVariables());
        withCode.setBizExt(withCode.getStartProcessBo().getBizExt());
        withCode.getBizExt().setBusinessCode("QJ-001");
        LiteFlowNodes.withContext(node, withCode).process();
        assertThat(withCode.getVariables()).containsEntry("autoPass", false).containsEntry("businessCode", "QJ-001");
    }

    private StartProcessContext executable(StartProcessBo bo) {
        StartProcessContext context = new StartProcessContext(bo);
        context.setBusinessId(bo.getBusinessId());
        context.setVariables(bo.getVariables());
        context.setBizExt(bo.getBizExt());
        return context;
    }

    @Test
    @DisplayName("执行：以草稿状态启动实例，保存业务扩展（实例 ID、业务 ID），返回实例与申请人任务")
    void execute() throws Exception {
        StartExecuteComponent node = ServiceFactory.create(StartExecuteComponent.class, ctx.insService, ctx.taskService, bizExtMapper);
        FlowInstance started = instance(100L, "draft", "7");
        when(ctx.insService.start(eq("B1"), any())).thenReturn(started);
        when(ctx.taskService.list(any())).thenReturn(List.<Task>of(task(9L, 100L)));
        StartProcessBo bo = bo("B1");
        bo.getBizExt().setBusinessTitle("请假三天");
        StartProcessContext context = executable(bo);

        LiteFlowNodes.withContext(node, context).process();

        ArgumentCaptor<FlowParams> params = ArgumentCaptor.forClass(FlowParams.class);
        verify(ctx.insService).start(eq("B1"), params.capture());
        assertThat(params.getValue().getHandler()).isEqualTo("7");
        assertThat(params.getValue().getFlowCode()).isEqualTo("leave");
        assertThat(params.getValue().getFlowStatus()).isEqualTo("draft");
        assertThat(params.getValue().getVariable()).isSameAs(bo.getVariables());
        ArgumentCaptor<FlowInstanceBizExt> bizExt = ArgumentCaptor.forClass(FlowInstanceBizExt.class);
        verify(bizExtMapper).saveOrUpdateByInstanceId(bizExt.capture());
        assertThat(bizExt.getValue().getInstanceId()).isEqualTo(100L);
        assertThat(bizExt.getValue().getBusinessId()).isEqualTo("B1");
        assertThat(bizExt.getValue().getBusinessTitle()).isEqualTo("请假三天");
        assertThat(context.getInstance()).isSameAs(started);
        assertThat(context.getStartProcessReturn().getProcessInstanceId()).isEqualTo(100L);
        assertThat(context.getStartProcessReturn().getTaskId()).isEqualTo(9L);
        ArgumentCaptor<Task> query = ArgumentCaptor.forClass(Task.class);
        verify(ctx.taskService).list(query.capture());
        assertThat(query.getValue().getInstanceId()).isEqualTo(100L);
    }

    @Test
    @DisplayName("执行：没有生成任务、第一个环节生成多个任务时拒绝")
    void executeTaskChecks() {
        StartExecuteComponent node = ServiceFactory.create(StartExecuteComponent.class, ctx.insService, ctx.taskService, bizExtMapper);
        when(ctx.insService.start(eq("B1"), any())).thenReturn(instance(100L, "draft", "7"));
        when(ctx.taskService.list(any())).thenReturn(List.of());
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, executable(bo("B1"))).process())
            .isInstanceOf(ServiceException.class).hasMessage("流程启动失败，未生成任务");

        when(ctx.taskService.list(any())).thenReturn(List.<Task>of(task(9L, 100L), task(10L, 100L)));
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, executable(bo("B1"))).process())
            .isInstanceOf(ServiceException.class).hasMessage("请检查流程第一个环节是否为申请人！");
    }

    @Test
    @DisplayName("执行：业务扩展只取请求中的业务编码与标题，主键、审计字段、删除标志等由服务端决定")
    void executeTakesOnlyBusinessFields() throws Exception {
        StartExecuteComponent node = ServiceFactory.create(StartExecuteComponent.class, ctx.insService, ctx.taskService, bizExtMapper);
        when(ctx.insService.start(eq("B1"), any())).thenReturn(instance(100L, "draft", "7"));
        when(ctx.taskService.list(any())).thenReturn(List.<Task>of(task(9L, 100L)));
        StartProcessBo bo = bo("B1");
        FlowInstanceBizExt forged = bo.getBizExt();
        forged.setId(123L);
        forged.setCreateBy(1L);
        forged.setCreateTime(LocalDateTime.of(2000, 1, 1, 0, 0));
        forged.setDelFlag("1");
        forged.setBusinessCode("QJ-001");
        forged.setBusinessTitle("请假");

        LiteFlowNodes.withContext(node, executable(bo)).process();

        ArgumentCaptor<FlowInstanceBizExt> saved = ArgumentCaptor.forClass(FlowInstanceBizExt.class);
        verify(bizExtMapper).saveOrUpdateByInstanceId(saved.capture());
        FlowInstanceBizExt value = saved.getValue();
        assertThat(value.getBusinessCode()).isEqualTo("QJ-001");
        assertThat(value.getBusinessTitle()).isEqualTo("请假");
        assertThat(value.getId()).isNull();
        assertThat(value.getCreateBy()).isNull();
        assertThat(value.getCreateTime()).isNull();
        assertThat(value.getDelFlag()).isNull();
    }

    private StartProcessContext resumable(FlowInstance existing) {
        StartProcessBo bo = bo("B1");
        bo.getBizExt().setBusinessTitle("请假（修改）");
        StartProcessContext context = executable(bo);
        context.setExistingInstance(existing);
        return context;
    }

    @Test
    @DisplayName("续提交：审批中、已完成等状态时按单据状态拒绝；缺少任务时拒绝")
    void resumeChecks() {
        StartResumeComponent node = ServiceFactory.create(StartResumeComponent.class, ctx.taskService, ctx.insService, bizExtMapper, ctx.defService);
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, resumable(instance(100L, "waiting", "7"))).process())
            .isInstanceOf(ServiceException.class).hasMessage("该单据已提交过申请,正在审批中！");
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, resumable(instance(100L, "finish", "7"))).process())
            .isInstanceOf(ServiceException.class).hasMessage("该单据已完成申请！");
        when(ctx.taskService.list(any())).thenReturn(List.of());
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, resumable(instance(100L, "back", "7"))).process())
            .isInstanceOf(ServiceException.class).hasMessage("流程实例缺少任务，请检查流程定义配置");
    }

    @Test
    @DisplayName("续提交：合并变量并更新实例、更新业务扩展，返回申请人任务")
    void resume() throws Exception {
        StartResumeComponent node = ServiceFactory.create(StartResumeComponent.class, ctx.taskService, ctx.insService, bizExtMapper, ctx.defService);
        when(ctx.taskService.list(any())).thenReturn(List.<Task>of(task(9L, 100L)));
        FlowInstance existing = instance(100L, "back", "7");
        StartProcessContext context = resumable(existing);

        LiteFlowNodes.withContext(node, context).process();

        verify(ctx.taskService).mergeVariable(existing, context.getVariables());
        verify(ctx.insService).updateById(existing);
        ArgumentCaptor<FlowInstanceBizExt> bizExt = ArgumentCaptor.forClass(FlowInstanceBizExt.class);
        verify(bizExtMapper).saveOrUpdateByInstanceId(bizExt.capture());
        assertThat(bizExt.getValue().getInstanceId()).isEqualTo(100L);
        assertThat(bizExt.getValue().getBusinessId()).isEqualTo("B1");
        assertThat(bizExt.getValue().getBusinessTitle()).isEqualTo("请假（修改）");
        assertThat(context.getStartProcessReturn().getProcessInstanceId()).isEqualTo(100L);
        assertThat(context.getStartProcessReturn().getTaskId()).isEqualTo(9L);
    }

    @Test
    @DisplayName("续提交：只有发起人（或超级管理员）能重新提交已有的流程实例，其他人拒绝且不改动实例")
    void resumeRequiresInitiator() throws Exception {
        StartResumeComponent node = ServiceFactory.create(StartResumeComponent.class, ctx.taskService, ctx.insService, bizExtMapper, ctx.defService);
        when(ctx.taskService.list(any())).thenReturn(List.<Task>of(task(9L, 100L)));
        FlowInstance others = instance(100L, "back", "3");

        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, resumable(others)).process())
            .isInstanceOf(ServiceException.class).hasMessage("权限不足，无法重新提交流程!");
        verify(ctx.taskService, never()).mergeVariable(any(), any());
        verify(ctx.insService, never()).updateById(any());
        verify(bizExtMapper, never()).saveOrUpdateByInstanceId(any());

        ctx.loginAsSuperAdmin();
        LiteFlowNodes.withContext(node, resumable(instance(100L, "back", "3"))).process();
        verify(ctx.insService).updateById(any());
    }

    @Test
    @DisplayName("续提交：实例没有发起人时，普通用户不能重新提交")
    void resumeWithoutInitiator() {
        StartResumeComponent node = ServiceFactory.create(StartResumeComponent.class, ctx.taskService, ctx.insService, bizExtMapper, ctx.defService);
        when(ctx.taskService.list(any())).thenReturn(List.<Task>of(task(9L, 100L)));
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, resumable(instance(100L, "draft", null))).process())
            .isInstanceOf(ServiceException.class).hasMessage("权限不足，无法重新提交流程!");
    }

    @Test
    @DisplayName("续提交：变量与请求中的变量相同")
    void resumeVariables() throws Exception {
        StartResumeComponent node = ServiceFactory.create(StartResumeComponent.class, ctx.taskService, ctx.insService, bizExtMapper, ctx.defService);
        when(ctx.taskService.list(any())).thenReturn(List.<Task>of(task(9L, 100L)));
        StartProcessContext context = resumable(instance(100L, "cancel", "7"));
        LiteFlowNodes.withContext(node, context).process();
        ArgumentCaptor<Map<String, Object>> merged = ArgumentCaptor.forClass(Map.class);
        verify(ctx.taskService).mergeVariable(any(), merged.capture());
        assertThat(merged.getValue()).containsEntry("days", 3);
    }

    @Test
    @DisplayName("续提交：请求的流程编码与已有实例的流程不同时拒绝，不改动实例")
    void resumeRequiresSameFlow() {
        StartResumeComponent node = ServiceFactory.create(StartResumeComponent.class, ctx.taskService, ctx.insService,
            bizExtMapper, ctx.defService);
        when(ctx.taskService.list(any())).thenReturn(List.<Task>of(task(9L, 100L)));
        StartProcessContext context = resumable(instance(100L, "back", "7"));
        context.getStartProcessBo().setFlowCode("overtime");

        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, context).process())
            .isInstanceOf(ServiceException.class)
            .hasMessage("该单据已发起流程【leave】，不能以流程【overtime】重新提交");
        verify(ctx.taskService, never()).mergeVariable(any(), any());
        verify(ctx.insService, never()).updateById(any());
        verify(bizExtMapper, never()).saveOrUpdateByInstanceId(any());
    }

}
