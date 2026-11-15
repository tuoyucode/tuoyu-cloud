package org.tuoyu.workflow.liteflow.complete;

import org.dromara.warm.flow.core.dto.FlowParams;
import org.dromara.warm.flow.core.entity.User;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.dromara.warm.flow.orm.entity.FlowUser;
import org.dromara.warm.flow.orm.mapper.FlowNodeMapper;
import org.dromara.warm.flow.orm.mapper.FlowTaskMapper;
import org.dromara.warm.flow.orm.entity.FlowNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.workflow.domain.bo.CompleteTaskBo;
import org.tuoyu.workflow.domain.bo.FlowCopyBo;
import org.tuoyu.workflow.domain.context.CompleteTaskContext;
import org.tuoyu.workflow.support.LiteFlowNodes;
import org.tuoyu.workflow.support.ServiceFactory;
import org.tuoyu.workflow.support.Tables;
import org.tuoyu.workflow.support.WorkflowTestContext;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("办理任务链路的节点")
class CompleteComponentsContractTest {

    private WorkflowTestContext ctx;
    private FlowTaskMapper taskMapper;
    private FlowNodeMapper nodeMapper;

    @BeforeAll
    static void tables() {
        Tables.register();
    }

    @BeforeEach
    void setUp() {
        ctx = WorkflowTestContext.open().loginAs(7L);
        taskMapper = mock(FlowTaskMapper.class);
        nodeMapper = mock(FlowNodeMapper.class);
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    private static FlowTask task(long id, long instanceId) {
        FlowTask task = new FlowTask();
        task.setId(id);
        task.setInstanceId(instanceId);
        task.setNodeCode("node" + id);
        task.setDefinitionId(10L);
        return task;
    }

    private static FlowInstance instance(long id, String status, String variableJson) {
        FlowInstance instance = new FlowInstance();
        instance.setId(id);
        instance.setFlowStatus(status);
        instance.setCreateBy("3");
        instance.setVariable(variableJson);
        return instance;
    }

    private static Set<String> split(Object value) {
        return new HashSet<>(Arrays.asList(String.valueOf(value).split(",")));
    }

    @Test
    @DisplayName("节点 ID 与类型")
    void nodeIds() {
        assertThat(LiteFlowNodes.nodeId(CompletePrepareComponent.class)).isEqualTo("completePrepare");
        assertThat(LiteFlowNodes.nodeId(CompleteExecuteComponent.class)).isEqualTo("completeExecute");
        assertThat(LiteFlowNodes.nodeId(CompleteNeedAutoPassComponent.class)).isEqualTo("completeNeedAutoPass");
        assertThat(LiteFlowNodes.nodeId(CompleteAutoPassComponent.class)).isEqualTo("completeAutoPass");
        assertThat(com.yomahub.liteflow.core.NodeBooleanComponent.class).isAssignableFrom(CompleteNeedAutoPassComponent.class);
    }

    @Test
    @DisplayName("准备：任务、流程实例不存在时拒绝")
    void prepareMissing() {
        CompletePrepareComponent node = ServiceFactory.create(CompletePrepareComponent.class, taskMapper, ctx.insService, nodeMapper);
        CompleteTaskBo bo = new CompleteTaskBo();
        bo.setTaskId(9L);
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, new CompleteTaskContext(bo)).process())
            .isInstanceOf(ServiceException.class).hasMessage("流程任务不存在或任务已审批！");

        when(taskMapper.selectById(9L)).thenReturn(task(9L, 100L));
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, new CompleteTaskContext(bo)).process())
            .isInstanceOf(ServiceException.class).hasMessage("流程实例不存在");
    }

    @Test
    @DisplayName("准备：加载任务与实例；抄送人、消息类型、通知放入变量；草稿、撤销、退回状态再次办理时标记为申请人提交")
    void prepare() throws Exception {
        CompletePrepareComponent node = ServiceFactory.create(CompletePrepareComponent.class, taskMapper, ctx.insService, nodeMapper);
        when(taskMapper.selectById(9L)).thenReturn(task(9L, 100L));
        when(ctx.insService.getById(100L)).thenReturn(instance(100L, "back", "{}"));
        FlowCopyBo copy = new FlowCopyBo();
        copy.setUserId(5L);
        CompleteTaskBo bo = new CompleteTaskBo();
        bo.setTaskId(9L);
        bo.setFlowCopyList(List.of(copy));
        bo.setMessageType(List.of("1"));
        bo.setNotice("请审批");
        bo.getVariables().put("amount", 10);
        CompleteTaskContext context = new CompleteTaskContext(bo);

        LiteFlowNodes.withContext(node, context).process();

        assertThat(context.getFlowTask().getId()).isEqualTo(9L);
        assertThat(context.getInstance().getId()).isEqualTo(100L);
        Map<String, Object> variables = bo.getVariables();
        assertThat(variables).containsEntry("amount", 10).containsEntry("flowCopyList", List.of(copy))
            .containsEntry("messageType", List.of("1")).containsEntry("messageNotice", "请审批").containsEntry("submit", true);

        when(ctx.insService.getById(100L)).thenReturn(instance(100L, "waiting", "{}"));
        CompleteTaskBo approve = new CompleteTaskBo();
        approve.setTaskId(9L);
        LiteFlowNodes.withContext(node, new CompleteTaskContext(approve)).process();
        assertThat(approve.getVariables()).doesNotContainKey("submit");
    }

    /** 当前任务所在节点（node9，定义 10）的扩展属性 */
    private void currentNodeExt(String ext) {
        FlowNode current = new FlowNode();
        current.setNodeCode("node9");
        current.setDefinitionId(10L);
        current.setExt(ext);
        when(nodeMapper.selectOne(any())).thenReturn(current);
    }

    @Test
    @DisplayName("准备：弹窗选择的办理人转为“pass:变量名”“back:变量名”两个变量；实例中已有该变量时与原值合并")
    void prepareAssignees() throws Exception {
        CompletePrepareComponent node = ServiceFactory.create(CompletePrepareComponent.class, taskMapper, ctx.insService, nodeMapper);
        when(taskMapper.selectById(9L)).thenReturn(task(9L, 100L));
        when(ctx.insService.getById(100L)).thenReturn(instance(100L, "waiting", "{\"leader\":\"1,2\"}"));
        currentNodeExt("[{\"code\":\"ButtonPermissionEnum\",\"value\":\"back,pop,termination\"}]");
        CompleteTaskBo bo = new CompleteTaskBo();
        bo.setTaskId(9L);
        Map<String, Object> assignees = new HashMap<>();
        assignees.put("leader", "2,3");
        assignees.put("finance", "8");
        bo.setAssigneeMap(assignees);

        LiteFlowNodes.withContext(node, new CompleteTaskContext(bo)).process();

        Map<String, Object> variables = bo.getVariables();
        assertThat(split(variables.get("pass:leader"))).containsExactlyInAnyOrder("1", "2", "3");
        assertThat(split(variables.get("back:leader"))).containsExactlyInAnyOrder("1", "2", "3");
        assertThat(variables).containsEntry("pass:finance", "8").containsEntry("back:finance", "8");
    }

    @Test
    @DisplayName("准备：当前节点没有开启“弹窗选人”按钮时，不接受请求中指定的下一节点办理人")
    void prepareAssigneesRequirePopButton() {
        CompletePrepareComponent node = ServiceFactory.create(CompletePrepareComponent.class, taskMapper, ctx.insService, nodeMapper);
        when(taskMapper.selectById(9L)).thenReturn(task(9L, 100L));
        when(ctx.insService.getById(100L)).thenReturn(instance(100L, "waiting", "{}"));
        for (String ext : new String[]{"[{\"code\":\"ButtonPermissionEnum\",\"value\":\"back,termination\"}]", "[]", null}) {
            currentNodeExt(ext);
            CompleteTaskBo bo = new CompleteTaskBo();
            bo.setTaskId(9L);
            bo.setAssigneeMap(new HashMap<>(Map.of("leader", "8")));
            assertThatThrownBy(() -> LiteFlowNodes.withContext(node, new CompleteTaskContext(bo)).process())
                .as(String.valueOf(ext))
                .isInstanceOf(ServiceException.class).hasMessage("当前节点未开启弹窗选人，不能指定下一节点的办理人");
            assertThat(bo.getVariables()).doesNotContainKeys("pass:leader", "back:leader");
        }
    }

    @Test
    @DisplayName("准备：没有指定下一节点办理人时不检查按钮")
    void prepareWithoutAssignees() throws Exception {
        CompletePrepareComponent node = ServiceFactory.create(CompletePrepareComponent.class, taskMapper, ctx.insService, nodeMapper);
        when(taskMapper.selectById(9L)).thenReturn(task(9L, 100L));
        when(ctx.insService.getById(100L)).thenReturn(instance(100L, "waiting", "{}"));
        CompleteTaskBo bo = new CompleteTaskBo();
        bo.setTaskId(9L);
        bo.setAssigneeMap(new HashMap<>());
        LiteFlowNodes.withContext(node, new CompleteTaskContext(bo)).process();
        assertThat(bo.getVariables()).doesNotContainKey("pass:leader");
    }

    @Test
    @DisplayName("准备：请求中的发起人、业务 ID、业务编码、自动审批、申请人提交等保留变量被去掉，不能借办理改写")
    void prepareDropsReservedVariables() throws Exception {
        CompletePrepareComponent node = ServiceFactory.create(CompletePrepareComponent.class, taskMapper, ctx.insService, nodeMapper);
        when(taskMapper.selectById(9L)).thenReturn(task(9L, 100L));
        when(ctx.insService.getById(100L)).thenReturn(instance(100L, "waiting", "{}"));
        CompleteTaskBo bo = new CompleteTaskBo();
        bo.setTaskId(9L);
        Map<String, Object> variables = new HashMap<>();
        variables.put("initiator", "99");
        variables.put("initiatorDeptId", 99L);
        variables.put("businessId", "other");
        variables.put("businessCode", "X");
        variables.put("autoPass", true);
        variables.put("submit", true);
        variables.put("amount", 10);
        bo.setVariables(variables);

        LiteFlowNodes.withContext(node, new CompleteTaskContext(bo)).process();

        assertThat(bo.getVariables()).containsEntry("amount", 10)
            .doesNotContainKeys("initiator", "initiatorDeptId", "businessId", "businessCode", "autoPass", "submit");
    }

    @Test
    @DisplayName("执行：按请求构建办理参数（通过、待审核、历史状态 pass），读取实例的自动审批开关，然后跳转")
    void execute() throws Exception {
        CompleteExecuteComponent node = ServiceFactory.create(CompleteExecuteComponent.class, ctx.taskService);
        CompleteTaskBo bo = new CompleteTaskBo();
        bo.setTaskId(9L);
        bo.setHandler("7");
        bo.setMessage("同意");
        bo.setFileId("11,12");
        bo.getVariables().put("ignore", true);
        bo.getVariables().put("amount", 10);
        CompleteTaskContext context = new CompleteTaskContext(bo);
        context.setFlowTask(task(9L, 100L));
        context.setInstance(instance(100L, "waiting", "{\"autoPass\":true}"));

        LiteFlowNodes.withContext(node, context).process();

        ArgumentCaptor<FlowParams> params = ArgumentCaptor.forClass(FlowParams.class);
        verify(ctx.taskService).skip(eq(9L), params.capture());
        FlowParams p = params.getValue();
        assertThat(p.getHandler()).isEqualTo("7");
        assertThat(p.getMessage()).isEqualTo("同意");
        assertThat(p.getSkipType()).isEqualTo("PASS");
        assertThat(p.getFlowStatus()).isEqualTo("waiting");
        assertThat(p.getHisStatus()).isEqualTo("pass");
        assertThat(p.getHisTaskExt()).isEqualTo("11,12");
        assertThat(p.isIgnore()).isTrue();
        assertThat(p.isIgnoreDepute()).isFalse();
        assertThat(p.isIgnoreCooperate()).isFalse();
        assertThat(p.getVariable()).containsEntry("amount", 10);
        assertThat(context.getFlowParams()).isSameAs(p);
        assertThat(context.getAutoPass()).isTrue();

        CompleteNeedAutoPassComponent need = new CompleteNeedAutoPassComponent();
        assertThat(LiteFlowNodes.withContext(need, context).processBoolean()).isTrue();
        context.setAutoPass(false);
        assertThat(LiteFlowNodes.withContext(need, context).processBoolean()).isFalse();
        context.setAutoPass(null);
        assertThat(LiteFlowNodes.withContext(need, context).processBoolean()).isFalse();
    }

    @Test
    @DisplayName("执行：实例没有自动审批变量时为 false")
    void executeWithoutAutoPass() throws Exception {
        CompleteExecuteComponent node = ServiceFactory.create(CompleteExecuteComponent.class, ctx.taskService);
        CompleteTaskBo bo = new CompleteTaskBo();
        bo.setTaskId(9L);
        CompleteTaskContext context = new CompleteTaskContext(bo);
        context.setFlowTask(task(9L, 100L));
        context.setInstance(instance(100L, "waiting", "{}"));
        LiteFlowNodes.withContext(node, context).process();
        assertThat(context.getAutoPass()).isFalse();
    }

    /**
     * 流程用户：users 中每项为 {任务 ID, 办理人}
     */
    private void handlers(long[][] users) {
        when(ctx.userService.getByAssociateds(anyList())).thenAnswer(inv -> {
            List<Long> ids = inv.getArgument(0);
            return Arrays.stream(users).filter(u -> ids.contains(u[0])).map(u -> {
                FlowUser user = new FlowUser();
                user.setAssociated(u[0]);
                user.setProcessedBy(String.valueOf(u[1]));
                user.setType("1");
                return (User) user;
            }).toList();
        });
    }

    @Test
    @DisplayName("自动审批：只跳过当前用户仍是办理人的后续任务，消息为“流程引擎自动审批！”，不继承抄送与通知")
    void autoPass() throws Exception {
        CompleteAutoPassComponent node = ServiceFactory.create(CompleteAutoPassComponent.class, ctx.taskService, taskMapper);
        when(taskMapper.selectList(any()))
            .thenReturn(List.of(task(9L, 100L), task(10L, 100L), task(11L, 100L)))
            .thenReturn(List.of(task(11L, 100L)));
        handlers(new long[][]{{9L, 7L}, {10L, 7L}, {11L, 8L}});
        CompleteTaskContext context = new CompleteTaskContext(new CompleteTaskBo());
        context.setFlowTask(task(9L, 100L));
        context.setFlowParams(FlowParams.build().message("同意"));

        LiteFlowNodes.withContext(node, context).process();

        ArgumentCaptor<FlowParams> params = ArgumentCaptor.forClass(FlowParams.class);
        verify(ctx.taskService).skip(eq(10L), params.capture());
        verify(ctx.taskService, never()).skip(eq(9L), any(FlowParams.class));
        verify(ctx.taskService, never()).skip(eq(11L), any(FlowParams.class));
        assertThat(params.getValue().getMessage()).isEqualTo("流程引擎自动审批！");
        assertThat(params.getValue().getVariable()).containsEntry("submit", false)
            .containsEntry("flowCopyList", List.of()).containsEntry("messageNotice", "");
    }

    @Test
    @DisplayName("自动审批：同一任务只办理一次（并行分支上当前用户有多个任务时，跳过后重新读取任务，不用过期的列表）")
    void autoPassEachTaskOnce() throws Exception {
        CompleteAutoPassComponent node = ServiceFactory.create(CompleteAutoPassComponent.class, ctx.taskService, taskMapper);
        when(taskMapper.selectList(any()))
            .thenReturn(List.of(task(9L, 100L), task(10L, 100L), task(11L, 100L)))
            .thenReturn(List.of(task(11L, 100L)))
            .thenReturn(List.of());
        handlers(new long[][]{{10L, 7L}, {11L, 7L}});
        CompleteTaskContext context = new CompleteTaskContext(new CompleteTaskBo());
        context.setFlowTask(task(9L, 100L));
        context.setFlowParams(FlowParams.build());

        LiteFlowNodes.withContext(node, context).process();

        verify(ctx.taskService, times(1)).skip(eq(10L), any(FlowParams.class));
        verify(ctx.taskService, times(1)).skip(eq(11L), any(FlowParams.class));
    }

    @Test
    @DisplayName("自动审批：没有登录用户（后台办理）时不自动审批")
    void autoPassWithoutUser() throws Exception {
        ctx.logout();
        CompleteAutoPassComponent node = ServiceFactory.create(CompleteAutoPassComponent.class, ctx.taskService, taskMapper);
        when(taskMapper.selectList(any())).thenReturn(List.of(task(9L, 100L), task(10L, 100L)));
        handlers(new long[][]{{10L, 7L}});
        CompleteTaskContext context = new CompleteTaskContext(new CompleteTaskBo());
        context.setFlowTask(task(9L, 100L));
        context.setFlowParams(FlowParams.build());
        LiteFlowNodes.withContext(node, context).process();
        verify(ctx.taskService, never()).skip(anyLong(), any(FlowParams.class));
    }

}
