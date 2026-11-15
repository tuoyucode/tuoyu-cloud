package org.tuoyu.workflow.liteflow.operation;

import jakarta.validation.ConstraintViolationException;
import org.dromara.warm.flow.core.dto.FlowParams;
import org.dromara.warm.flow.orm.entity.FlowNode;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.dromara.warm.flow.orm.mapper.FlowNodeMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.system.api.RemoteUserService;
import org.tuoyu.system.api.domain.vo.RemoteUserVo;
import org.tuoyu.workflow.common.enums.TaskOperationEnum;
import org.tuoyu.workflow.domain.bo.TaskOperationBo;
import org.tuoyu.workflow.domain.context.TaskOperationContext;
import org.tuoyu.workflow.service.IFlwCommonService;
import org.tuoyu.workflow.support.LiteFlowNodes;
import org.tuoyu.workflow.support.ServiceFactory;
import org.tuoyu.workflow.support.Tables;
import org.tuoyu.workflow.support.WorkflowTestContext;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("任务操作（委派、转办、加签、减签）链路的节点")
class TaskOperationComponentsContractTest {

    private WorkflowTestContext ctx;

    @BeforeAll
    static void tables() {
        Tables.register();
    }

    @BeforeEach
    void setUp() {
        ctx = WorkflowTestContext.open().loginAs(7L);
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    private static TaskOperationBo bo(String userId, List<String> userIds) {
        TaskOperationBo bo = new TaskOperationBo();
        bo.setTaskId(9L);
        bo.setUserId(userId);
        bo.setUserIds(userIds);
        bo.setMessage("请处理");
        return bo;
    }

    private static TaskOperationContext prepared(TaskOperationBo bo, TaskOperationEnum op) {
        TaskOperationContext context = new TaskOperationContext(bo, op.getCode());
        context.setOperation(op);
        context.setFlowParams(FlowParams.build());
        return context;
    }

    @Test
    @DisplayName("节点 ID")
    void nodeIds() {
        assertThat(LiteFlowNodes.nodeId(TaskOpPrepareComponent.class)).isEqualTo("taskOpPrepare");
        assertThat(LiteFlowNodes.nodeId(TaskOpLoadComponent.class)).isEqualTo("taskOpLoad");
        assertThat(LiteFlowNodes.nodeId(TaskOpExecuteComponent.class)).isEqualTo("taskOpExecute");
        assertThat(LiteFlowNodes.nodeId(TaskOpNeedNotifyComponent.class)).isEqualTo("taskOpNeedNotify");
        assertThat(LiteFlowNodes.nodeId(TaskOpNotifyComponent.class)).isEqualTo("taskOpNotify");
    }

    @Test
    @DisplayName("准备：未知操作类型时拒绝；按操作校验必填项（委派、转办要 userId，加签、减签要 userIds）")
    void prepareValidation() {
        TaskOpPrepareComponent node = new TaskOpPrepareComponent();
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, new TaskOperationContext(bo("5", null), "returnTask")).process())
            .isInstanceOf(ServiceException.class).hasMessage("Invalid operation type returnTask");
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, new TaskOperationContext(bo(null, List.of("5")), "transferTask")).process())
            .isInstanceOf(ConstraintViolationException.class);
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, new TaskOperationContext(bo("5", null), "addSignature")).process())
            .isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    @DisplayName("准备：委派、转办的办理人为 userId；加签为 userIds；减签为减少的办理人；只有超级管理员忽略办理权限")
    void prepareParams() throws Exception {
        TaskOpPrepareComponent node = new TaskOpPrepareComponent();
        TaskOperationContext delegate = new TaskOperationContext(bo("5", null), "delegateTask");
        LiteFlowNodes.withContext(node, delegate).process();
        assertThat(delegate.getOperation()).isEqualTo(TaskOperationEnum.DELEGATE_TASK);
        assertThat(delegate.getFlowParams().getAddHandlers()).containsExactly("5");
        assertThat(delegate.getFlowParams().getMessage()).isEqualTo("请处理");
        assertThat(delegate.getFlowParams().isIgnore()).isFalse();

        TaskOperationContext add = new TaskOperationContext(bo(null, List.of("5", "6")), "addSignature");
        LiteFlowNodes.withContext(node, add).process();
        assertThat(add.getFlowParams().getAddHandlers()).containsExactly("5", "6");

        ctx.loginAsSuperAdmin();
        TaskOperationContext reduce = new TaskOperationContext(bo(null, List.of("6")), "reductionSignature");
        LiteFlowNodes.withContext(node, reduce).process();
        assertThat(reduce.getFlowParams().getReductionHandlers()).containsExactly("6");
        assertThat(reduce.getFlowParams().isIgnore()).isTrue();
    }

    @Test
    @DisplayName("加载：任务、节点不存在时拒绝；加签、减签只能用于会签或票签节点")
    void load() throws Exception {
        FlowNodeMapper nodeMapper = mock(FlowNodeMapper.class);
        TaskOpLoadComponent node = ServiceFactory.create(TaskOpLoadComponent.class, ctx.taskService, nodeMapper);
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, prepared(bo("5", null), TaskOperationEnum.TRANSFER_TASK)).process())
            .isInstanceOf(ServiceException.class).hasMessage("任务不存在！");

        FlowTask task = new FlowTask();
        task.setId(9L);
        task.setNodeCode("a");
        task.setNodeName("部门审批");
        task.setDefinitionId(10L);
        when(ctx.taskService.getById(9L)).thenReturn(task);
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, prepared(bo("5", null), TaskOperationEnum.TRANSFER_TASK)).process())
            .isInstanceOf(ServiceException.class).hasMessage("流程节点不存在");

        FlowNode orSign = new FlowNode();
        orSign.setNodeCode("a");
        orSign.setNodeRatio("0");
        when(nodeMapper.selectOne(any())).thenReturn(orSign);
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, prepared(bo(null, List.of("5")), TaskOperationEnum.ADD_SIGNATURE)).process())
            .isInstanceOf(ServiceException.class).hasMessage("部门审批不是会签或票签节点！");
        assertThatThrownBy(() -> LiteFlowNodes.withContext(node, prepared(bo(null, List.of("5")), TaskOperationEnum.REDUCTION_SIGNATURE)).process())
            .isInstanceOf(ServiceException.class).hasMessage("部门审批不是会签或票签节点！");

        TaskOperationContext transfer = prepared(bo("5", null), TaskOperationEnum.TRANSFER_TASK);
        LiteFlowNodes.withContext(node, transfer).process();
        assertThat(transfer.getTask()).isSameAs(task);
        assertThat(transfer.getFlowNode()).isSameAs(orSign);

        FlowNode countersign = new FlowNode();
        countersign.setNodeRatio("100");
        when(nodeMapper.selectOne(any())).thenReturn(countersign);
        TaskOperationContext add = prepared(bo(null, List.of("5")), TaskOperationEnum.ADD_SIGNATURE);
        LiteFlowNodes.withContext(node, add).process();
        assertThat(add.getFlowNode()).isSameAs(countersign);
    }

    @Test
    @DisplayName("执行：按操作调用流程引擎并设置历史状态（depute、transfer、sign、sign_off），记录结果")
    void execute() throws Exception {
        TaskOpExecuteComponent node = ServiceFactory.create(TaskOpExecuteComponent.class, ctx.taskService);
        when(ctx.taskService.depute(eq(9L), any())).thenReturn(true);
        when(ctx.taskService.transfer(eq(9L), any())).thenReturn(false);
        when(ctx.taskService.addSignature(eq(9L), any())).thenReturn(true);
        when(ctx.taskService.reductionSignature(eq(9L), any())).thenReturn(true);

        String[][] cases = {{"DELEGATE_TASK", "depute", "true"}, {"TRANSFER_TASK", "transfer", "false"},
            {"ADD_SIGNATURE", "sign", "true"}, {"REDUCTION_SIGNATURE", "sign_off", "true"}};
        for (String[] c : cases) {
            TaskOperationContext context = prepared(bo("5", List.of("5")), TaskOperationEnum.valueOf(c[0]));
            LiteFlowNodes.withContext(node, context).process();
            assertThat(context.getFlowParams().getHisStatus()).as(c[0]).isEqualTo(c[1]);
            assertThat(context.isResult()).as(c[0]).isEqualTo(Boolean.parseBoolean(c[2]));
        }
        verify(ctx.taskService).depute(eq(9L), any());
        verify(ctx.taskService).transfer(eq(9L), any());
        verify(ctx.taskService).addSignature(eq(9L), any());
        verify(ctx.taskService).reductionSignature(eq(9L), any());
    }

    @Test
    @DisplayName("是否通知：操作成功且有消息类型时")
    void needNotify() throws Exception {
        TaskOpNeedNotifyComponent node = new TaskOpNeedNotifyComponent();
        TaskOperationBo bo = bo("5", null);
        TaskOperationContext context = prepared(bo, TaskOperationEnum.TRANSFER_TASK);
        context.setResult(true);
        assertThat(LiteFlowNodes.withContext(node, context).processBoolean()).isFalse();
        bo.setMessageType(List.of("1"));
        assertThat(LiteFlowNodes.withContext(node, context).processBoolean()).isTrue();
        context.setResult(false);
        assertThat(LiteFlowNodes.withContext(node, context).processBoolean()).isFalse();
    }

    @Test
    @DisplayName("通知：发给 userId 与 userIds 中的用户，跳转到我的待办；没有意见时用默认内容")
    void notifyUsers() throws Exception {
        IFlwCommonService commonService = mock(IFlwCommonService.class);
        RemoteUserService userService = mock(RemoteUserService.class);
        TaskOpNotifyComponent node = ServiceFactory.create(TaskOpNotifyComponent.class, commonService, userService);
        RemoteUserVo user = new RemoteUserVo();
        user.setUserId(5L);
        when(userService.selectListByIds(any())).thenReturn(List.of(user));

        TaskOperationBo bo = bo("5", List.of("6"));
        bo.setMessage(null);
        bo.setMessageType(List.of("1"));
        LiteFlowNodes.withContext(node, prepared(bo, TaskOperationEnum.TRANSFER_TASK)).process();

        ArgumentCaptor<java.util.Collection<Long>> ids = ArgumentCaptor.forClass(java.util.Collection.class);
        verify(userService).selectListByIds(ids.capture());
        assertThat(ids.getValue()).containsExactly(5L, 6L);
        verify(commonService).sendMessage(List.of("1"), "单据「转办」通知", "单据「转办」提醒", List.of(user), "/task/taskWaiting");

        IFlwCommonService silent = mock(IFlwCommonService.class);
        TaskOpNotifyComponent none = ServiceFactory.create(TaskOpNotifyComponent.class, silent, userService);
        TaskOperationBo empty = bo(null, null);
        empty.setMessageType(List.of("1"));
        LiteFlowNodes.withContext(none, prepared(empty, TaskOperationEnum.DELEGATE_TASK)).process();
        verifyNoInteractions(silent);
    }

    @Test
    @DisplayName("通知：有意见时用意见作为内容")
    void notifyWithMessage() throws Exception {
        IFlwCommonService commonService = mock(IFlwCommonService.class);
        RemoteUserService userService = mock(RemoteUserService.class);
        when(userService.selectListByIds(any())).thenReturn(List.of());
        TaskOpNotifyComponent node = ServiceFactory.create(TaskOpNotifyComponent.class, commonService, userService);
        TaskOperationBo bo = bo("5", null);
        bo.setMessageType(List.of("2"));
        LiteFlowNodes.withContext(node, prepared(bo, TaskOperationEnum.DELEGATE_TASK)).process();
        verify(commonService).sendMessage(eq(List.of("2")), eq("请处理"), eq("单据「委派」提醒"), anyList(), eq("/task/taskWaiting"));
    }

}
