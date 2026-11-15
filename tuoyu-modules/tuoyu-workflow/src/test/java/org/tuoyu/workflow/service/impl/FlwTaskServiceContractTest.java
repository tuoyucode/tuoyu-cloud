package org.tuoyu.workflow.service.impl;

import cn.dev33.satoken.exception.NotPermissionException;
import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yomahub.liteflow.core.FlowExecutor;
import com.yomahub.liteflow.flow.LiteflowResponse;
import org.dromara.warm.flow.core.dto.FlowParams;
import org.dromara.warm.flow.core.entity.HisTask;
import org.dromara.warm.flow.core.entity.Node;
import org.dromara.warm.flow.core.entity.Task;
import org.dromara.warm.flow.core.entity.User;
import org.dromara.warm.flow.orm.entity.FlowDefinition;
import org.dromara.warm.flow.orm.entity.FlowHisTask;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.dromara.warm.flow.orm.entity.FlowNode;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.dromara.warm.flow.orm.entity.FlowUser;
import org.dromara.warm.flow.orm.mapper.FlowHisTaskMapper;
import org.dromara.warm.flow.orm.mapper.FlowNodeMapper;
import org.dromara.warm.flow.orm.mapper.FlowTaskMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.tuoyu.common.core.domain.PageResult;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.mybatis.core.page.PageParam;
import org.tuoyu.system.api.RemoteUserService;
import org.tuoyu.system.api.domain.vo.RemoteUserVo;
import org.tuoyu.workflow.api.domain.RemoteStartProcessReturn;
import org.tuoyu.workflow.common.enums.TaskOperationEnum;
import org.tuoyu.workflow.domain.bo.BackProcessBo;
import org.tuoyu.workflow.domain.bo.CompleteTaskBo;
import org.tuoyu.workflow.domain.bo.FlowCopyBo;
import org.tuoyu.workflow.domain.bo.FlowNextNodeBo;
import org.tuoyu.workflow.domain.bo.FlowTaskBo;
import org.tuoyu.workflow.domain.bo.FlowTerminationBo;
import org.tuoyu.workflow.domain.bo.FlowUrgeTaskBo;
import org.tuoyu.workflow.domain.bo.StartProcessBo;
import org.tuoyu.workflow.domain.bo.TaskOperationBo;
import org.tuoyu.workflow.domain.context.CompleteTaskContext;
import org.tuoyu.workflow.domain.context.StartProcessContext;
import org.tuoyu.workflow.domain.context.TaskOperationContext;
import org.tuoyu.workflow.domain.vo.ButtonPermissionVo;
import org.tuoyu.workflow.domain.vo.FlowCopyVo;
import org.tuoyu.workflow.domain.vo.FlowHisTaskVo;
import org.tuoyu.workflow.domain.vo.FlowTaskVo;
import org.tuoyu.workflow.domain.vo.NodeExtVo;
import org.tuoyu.workflow.mapper.FlwCategoryMapper;
import org.tuoyu.workflow.mapper.FlwHisTaskMapper;
import org.tuoyu.workflow.mapper.FlwTaskMapper;
import org.tuoyu.workflow.service.IFlwCommonService;
import org.tuoyu.workflow.service.IFlwNodeExtService;
import org.tuoyu.workflow.service.IFlwTaskAssigneeService;
import org.tuoyu.workflow.support.ServiceFactory;
import org.tuoyu.workflow.support.Tables;
import org.tuoyu.workflow.support.WorkflowTestContext;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("任务服务")
class FlwTaskServiceContractTest {

    private WorkflowTestContext ctx;
    private FlowExecutor executor;
    private IdentifierGenerator idGenerator;
    private FlowTaskMapper taskMapper;
    private FlowHisTaskMapper hisTaskMapper;
    private FlwTaskMapper flwTaskMapper;
    private FlwHisTaskMapper flwHisTaskMapper;
    private FlwCategoryMapper categoryMapper;
    private FlowNodeMapper nodeMapper;
    private IFlwTaskAssigneeService assigneeService;
    private IFlwCommonService commonService;
    private IFlwNodeExtService nodeExtService;
    private RemoteUserService userService;
    private FlwTaskServiceImpl service;

    @BeforeAll
    static void tables() {
        Tables.register();
    }

    @BeforeEach
    void setUp() {
        executor = mock(FlowExecutor.class);
        idGenerator = mock(IdentifierGenerator.class);
        when(idGenerator.nextId(any())).thenReturn(555L);
        ctx = WorkflowTestContext.open(executor, idGenerator).loginAs(7L);
        taskMapper = mock(FlowTaskMapper.class);
        hisTaskMapper = mock(FlowHisTaskMapper.class);
        flwTaskMapper = mock(FlwTaskMapper.class);
        flwHisTaskMapper = mock(FlwHisTaskMapper.class);
        categoryMapper = mock(FlwCategoryMapper.class);
        nodeMapper = mock(FlowNodeMapper.class);
        assigneeService = mock(IFlwTaskAssigneeService.class);
        commonService = mock(IFlwCommonService.class);
        nodeExtService = mock(IFlwNodeExtService.class);
        userService = mock(RemoteUserService.class);
        service = ServiceFactory.create(FlwTaskServiceImpl.class, ctx.taskService, ctx.insService, ctx.defService,
            ctx.hisTaskService, ctx.nodeService, taskMapper, hisTaskMapper, flwTaskMapper, flwHisTaskMapper,
            categoryMapper, nodeMapper, assigneeService, commonService, nodeExtService, userService);
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    private static LiteflowResponse success() {
        LiteflowResponse response = new LiteflowResponse();
        response.setSuccess(true);
        return response;
    }

    private static FlowTask task(long id, long instanceId) {
        FlowTask task = new FlowTask();
        task.setId(id);
        task.setInstanceId(instanceId);
        task.setDefinitionId(10L);
        task.setNodeCode("approve");
        task.setNodeName("部门审批");
        return task;
    }

    private static FlowInstance instance(long id, String status, String createBy) {
        FlowInstance instance = new FlowInstance();
        instance.setId(id);
        instance.setDefinitionId(10L);
        instance.setBusinessId("123-2");
        instance.setFlowStatus(status);
        instance.setCreateBy(createBy);
        instance.setVariable("{}");
        return instance;
    }

    private static FlowUser flowUser(long taskId, String userId, String type) {
        FlowUser user = new FlowUser();
        user.setAssociated(taskId);
        user.setProcessedBy(userId);
        user.setType(type);
        return user;
    }

    private static RemoteUserVo remoteUser(long id) {
        RemoteUserVo vo = new RemoteUserVo();
        vo.setUserId(id);
        return vo;
    }

    /** 任务 9（实例 100、发起人 3），办理人 1（审批人）、4（抄送） */
    private void runningTask() {
        when(ctx.taskService.getById(9L)).thenReturn(task(9L, 100L));
        when(ctx.insService.getById(100L)).thenReturn(instance(100L, "waiting", "3"));
        when(ctx.userService.getByAssociateds(anyList())).thenReturn(List.<User>of(flowUser(9L, "1", "1"), flowUser(9L, "4", "4")));
        when(ctx.userService.getByAssociateds(anyList(), anyString())).thenReturn(List.of());
    }

    private void definitionAndNode() {
        FlowDefinition definition = new FlowDefinition();
        definition.setId(10L);
        definition.setFlowCode("mes_material_supplement");
        definition.setFlowName("补料申请");
        definition.setVersion("1");
        definition.setFormCustom("Y");
        definition.setFormPath(" mes/material-request/approval-detail ");
        when(ctx.defService.getById(10L)).thenReturn(definition);
        FlowNode node = new FlowNode();
        node.setNodeCode("approve");
        node.setNodeRatio("0");
        node.setExt("[]");
        when(nodeMapper.selectOne(any())).thenReturn(node);
        when(nodeExtService.parseNodeExt(any(), any())).thenReturn(new NodeExtVo());
        when(commonService.applyNodeCode(10L)).thenReturn("start");
    }

    // ---------------------------------------------------------------- 链路

    @Test
    @DisplayName("启动：执行 startProcessChain，上下文携带请求，返回链路给出的结果")
    void startRunsChain() {
        RemoteStartProcessReturn result = new RemoteStartProcessReturn();
        result.setProcessInstanceId(100L);
        result.setTaskId(9L);
        AtomicReference<Object> seen = new AtomicReference<>();
        when(executor.execute2Resp(eq("startProcessChain"), isNull(), any(Object.class))).thenAnswer(inv -> {
            StartProcessContext context = inv.getArgument(2);
            seen.set(context);
            context.setStartProcessReturn(result);
            return success();
        });
        StartProcessBo bo = new StartProcessBo();
        bo.setBusinessId("B1");
        bo.setFlowCode("leave");

        assertThat(service.startWorkFlow(bo)).isSameAs(result);
        assertThat(((StartProcessContext) seen.get()).getStartProcessBo()).isSameAs(bo);
    }

    @Test
    @DisplayName("办理：执行 completeTaskChain；链路中的业务异常原样抛出")
    void completeRunsChain() {
        CompleteTaskBo bo = new CompleteTaskBo();
        bo.setTaskId(9L);
        AtomicReference<Object> seen = new AtomicReference<>();
        when(executor.execute2Resp(eq("completeTaskChain"), isNull(), any(Object.class))).thenAnswer(inv -> {
            seen.set(inv.getArgument(2));
            return success();
        });
        service.completeTask(bo);
        assertThat(((CompleteTaskContext) seen.get()).getCompleteTaskBo()).isSameAs(bo);

        LiteflowResponse failed = mock(LiteflowResponse.class);
        when(failed.isSuccess()).thenReturn(false);
        when(failed.getCause()).thenReturn(new ServiceException("流程任务不存在或任务已审批！"));
        when(executor.execute2Resp(eq("completeTaskChain"), isNull(), any(Object.class))).thenReturn(failed);
        assertThatThrownBy(() -> service.completeTask(bo))
            .isInstanceOf(ServiceException.class).hasMessage("流程任务不存在或任务已审批！");
    }

    @Test
    @DisplayName("任务操作：执行 taskOperationChain；操作没有生效时说明是哪种操作失败")
    void taskOperation() {
        when(executor.execute2Resp(eq("taskOperationChain"), isNull(), any(Object.class))).thenAnswer(inv -> {
            TaskOperationContext context = inv.getArgument(2);
            assertThat(context.getTaskOperation()).isEqualTo("transferTask");
            context.setOperation(TaskOperationEnum.TRANSFER_TASK);
            context.setResult(false);
            return success();
        });
        TaskOperationBo bo = new TaskOperationBo();
        bo.setTaskId(9L);
        assertThatThrownBy(() -> service.taskOperation(bo, "transferTask"))
            .isInstanceOf(ServiceException.class).hasMessage("转办失败，任务未更新");
    }

    // ---------------------------------------------------------------- 查询任务

    @Test
    @DisplayName("查询任务：任务上没有表单路径时取流程定义的（去掉首尾空白）；带流程信息、按钮、抄送、自定义参数与是否申请人节点")
    void selectById() {
        runningTask();
        definitionAndNode();
        NodeExtVo ext = new NodeExtVo();
        ext.setButtonPermissions(List.of(new ButtonPermissionVo("back", true)));
        ext.setCopySettings(Set.of("5"));
        ext.setVariables(Map.of("k", "v"));
        when(nodeExtService.parseNodeExt(any(), any())).thenReturn(ext);
        ctx.loginAs(1L);

        FlowTaskVo vo = service.selectById(9L);

        assertThat(vo.getFormPath()).isEqualTo("mes/material-request/approval-detail");
        assertThat(vo.getFormCustom()).isEqualTo("Y");
        assertThat(vo.getBusinessId()).isEqualTo("123-2");
        assertThat(vo.getFlowStatus()).isEqualTo("waiting");
        assertThat(vo.getFlowCode()).isEqualTo("mes_material_supplement");
        assertThat(vo.getFlowName()).isEqualTo("补料申请");
        assertThat(vo.getVersion()).isEqualTo("1");
        assertThat(vo.getNodeRatio()).isEqualTo("0");
        assertThat(vo.getApplyNode()).isFalse();
        assertThat(vo.getButtonList()).extracting(ButtonPermissionVo::getCode).containsExactly("back");
        assertThat(vo.getCopyList()).extracting(FlowCopyVo::getUserId).containsExactly(5L);
        assertThat(vo.getVarList()).isEqualTo(Map.of("k", "v"));
    }

    @Test
    @DisplayName("查询任务：任务上有表单路径时以任务的为准；没有扩展属性时按钮、抄送、参数为空集合；任务不存在时为 null")
    void selectByIdDefaults() {
        runningTask();
        definitionAndNode();
        FlowTask withPath = task(9L, 100L);
        withPath.setFormPath("mes/defect/review");
        when(ctx.taskService.getById(9L)).thenReturn(withPath);
        ctx.grant("workflow:task:list");

        FlowTaskVo vo = service.selectById(9L);

        assertThat(vo.getFormPath()).isEqualTo("mes/defect/review");
        assertThat(vo.getButtonList()).isEmpty();
        assertThat(vo.getCopyList()).isEmpty();
        assertThat(vo.getVarList()).isEmpty();
        assertThat(service.selectById(404L)).isNull();
    }

    @Test
    @DisplayName("查询任务：只有任务的办理人、抄送人、发起人与任务管理员能查看")
    void selectByIdAccess() {
        runningTask();
        definitionAndNode();
        assertThatThrownBy(() -> service.selectById(9L)).isInstanceOf(NotPermissionException.class);
        ctx.loginAs(4L);
        assertThat(service.selectById(9L)).isNotNull();
        ctx.loginAs(3L);
        assertThat(service.selectById(9L)).isNotNull();
        ctx.loginAs(8L).grant("workflow:task:edit");
        assertThat(service.selectById(9L)).isNotNull();
    }

    @Test
    @DisplayName("查询任务：流程实例、流程定义不存在时拒绝；节点编码不存在时返回业务异常")
    void selectByIdMissing() {
        runningTask();
        definitionAndNode();
        ctx.grant("workflow:task:list");
        when(ctx.insService.getById(100L)).thenReturn(null);
        assertThatThrownBy(() -> service.selectById(9L)).isInstanceOf(ServiceException.class).hasMessage("流程实例不存在");
        when(ctx.insService.getById(100L)).thenReturn(instance(100L, "waiting", "3"));
        when(ctx.defService.getById(10L)).thenReturn(null);
        assertThatThrownBy(() -> service.selectById(9L)).isInstanceOf(ServiceException.class).hasMessage("流程定义不存在");
    }

    @Test
    @DisplayName("查询任务：节点编码在流程定义中不存在时返回带原因的业务异常（不是 500）")
    void selectByIdMissingNode() {
        runningTask();
        definitionAndNode();
        ctx.grant("workflow:task:list");
        when(nodeMapper.selectOne(any())).thenReturn(null);
        assertThatThrownBy(() -> service.selectById(9L))
            .isInstanceOf(ServiceException.class).hasMessage("当前【approve】节点编码不存在");
    }

    // ---------------------------------------------------------------- 办理人

    @Test
    @DisplayName("当前办理人：对外查询校验读取权限（与任务无关的用户被拒绝），跳过空 ID 与已结束的任务")
    void currentTaskAllUser() {
        runningTask();
        assertThatThrownBy(() -> service.currentTaskAllUser(List.of(9L))).isInstanceOf(NotPermissionException.class);

        ctx.grant("workflow:task:list");
        when(userService.selectListByIds(any())).thenReturn(List.of(remoteUser(1L), remoteUser(4L)));
        List<RemoteUserVo> users = service.currentTaskAllUser(Arrays.asList(9L, null, 404L));
        assertThat(users).extracting(RemoteUserVo::getUserId).containsExactly(1L, 4L);
        ArgumentCaptor<java.util.Collection<Long>> ids = ArgumentCaptor.forClass(java.util.Collection.class);
        verify(userService).selectListByIds(ids.capture());
        assertThat(ids.getValue()).containsExactlyInAnyOrder(1L, 4L);
        assertThat(service.currentTaskAllUser(List.of())).isEmpty();
    }

    @Test
    @DisplayName("当前办理人：对流程参与人返回的办理人不带邮箱与手机号（字段保留，值为 null）")
    void currentTaskAllUserHidesContacts() {
        runningTask();
        ctx.loginAs(3L);
        RemoteUserVo full = remoteUser(1L);
        full.setUserName("zhangsan");
        full.setNickName("张三");
        full.setDeptId(20L);
        full.setEmail("a@x.com");
        full.setPhoneNumber("13800000000");
        when(userService.selectListByIds(any())).thenReturn(List.of(full));

        RemoteUserVo vo = service.currentTaskAllUser(List.of(9L)).getFirst();

        assertThat(vo.getUserId()).isEqualTo(1L);
        assertThat(vo.getUserName()).isEqualTo("zhangsan");
        assertThat(vo.getNickName()).isEqualTo("张三");
        assertThat(vo.getDeptId()).isEqualTo(20L);
        assertThat(vo.getEmail()).isNull();
        assertThat(vo.getPhoneNumber()).isNull();
        assertThat(full.getEmail()).as("不修改系统模块返回的对象").isEqualTo("a@x.com");
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("催办：校验读取后按办理人的完整信息发送（邮件需要邮箱）；与任务无关的用户不能催办")
    void urgeUsesContacts() {
        runningTask();
        ctx.grant("workflow:task:edit");
        RemoteUserVo full = remoteUser(1L);
        full.setEmail("a@x.com");
        when(userService.selectListByIds(any())).thenReturn(List.of(full));
        FlowUrgeTaskBo bo = new FlowUrgeTaskBo();
        bo.setTaskIdList(List.of(9L));
        bo.setMessageType(List.of("2"));
        bo.setMessage("请尽快处理");

        service.urgeTask(bo);

        ArgumentCaptor<List<RemoteUserVo>> users = ArgumentCaptor.forClass(List.class);
        verify(commonService).sendMessage(eq(List.of("2")), eq("请尽快处理"), eq("单据审批提醒"), users.capture(), eq("/task/taskWaiting"));
        assertThat(users.getValue()).extracting(RemoteUserVo::getEmail).containsExactly("a@x.com");

        ctx.close();
        ctx = WorkflowTestContext.open(executor, idGenerator).loginAs(7L);
        runningTask();
        assertThatThrownBy(() -> service.urgeTask(bo)).isInstanceOf(NotPermissionException.class);
    }

    @Test
    @DisplayName("内部取办理人：不校验读取权限；没有任务或任务 ID 为空时返回空列表")
    void selectHandlers() {
        runningTask();
        when(userService.selectListByIds(Set.of(1L, 4L))).thenReturn(List.of(remoteUser(1L)));
        assertThat(service.selectHandlersByTaskIds(List.of(9L))).extracting(RemoteUserVo::getUserId).containsExactly(1L);
        assertThat(service.selectHandlersByTaskIds(List.of())).isEmpty();
        assertThat(service.selectHandlersByTaskIds(null)).isEmpty();
        assertThat(service.selectHandlersByTaskIds(Arrays.asList((Long) null))).isEmpty();
    }

    @Test
    @DisplayName("催办：没有选择任务、所选任务没有办理人时拒绝；否则按消息类型通知办理人，跳转到我的待办")
    void urge() {
        FlowUrgeTaskBo bo = new FlowUrgeTaskBo();
        bo.setTaskIdList(List.of());
        assertThatThrownBy(() -> service.urgeTask(bo)).isInstanceOf(ServiceException.class).hasMessage("请选择要催办的任务");

        runningTask();
        ctx.grant("workflow:task:edit");
        bo.setTaskIdList(List.of(9L));
        bo.setMessageType(List.of("1"));
        bo.setMessage("请尽快处理");
        when(userService.selectListByIds(any())).thenReturn(List.of());
        assertThatThrownBy(() -> service.urgeTask(bo)).isInstanceOf(ServiceException.class).hasMessage("所选任务没有办理人，无法催办");

        when(userService.selectListByIds(any())).thenReturn(List.of(remoteUser(1L)));
        service.urgeTask(bo);
        verify(commonService).sendMessage(eq(List.of("1")), eq("请尽快处理"), eq("单据审批提醒"), anyList(), eq("/task/taskWaiting"));
    }

    @Test
    @DisplayName("修改办理人：没有选择任务时拒绝；替换这些任务的办理人为指定用户（审批人类型）")
    void updateAssignee() {
        assertThatThrownBy(() -> service.updateAssignee(List.of(), "1"))
            .isInstanceOf(ServiceException.class).hasMessage("请选择要修改办理人的任务");

        when(taskMapper.selectList(any())).thenReturn(List.of(task(9L, 100L), task(10L, 100L)));
        service.updateAssignee(List.of(9L, 10L), "5");
        verify(ctx.userService).deleteByTaskIds(List.of(9L, 10L));
        ArgumentCaptor<List<User>> saved = ArgumentCaptor.forClass(List.class);
        verify(ctx.userService).saveBatch(saved.capture());
        assertThat(saved.getValue()).extracting(User::getAssociated).containsExactly(9L, 10L);
        assertThat(saved.getValue()).extracting(User::getProcessedBy).containsOnly("5");
        assertThat(saved.getValue()).extracting(User::getType).containsOnly("1");
    }

    // ---------------------------------------------------------------- 退回、终止

    @Test
    @DisplayName("退回：任务、实例不存在或单据状态不允许时拒绝；退回到申请人节点时流程状态为 back，否则为 waiting")
    void back() {
        BackProcessBo bo = new BackProcessBo();
        bo.setTaskId(9L);
        bo.setNodeCode("start");
        bo.setMessage("资料不全");
        bo.setFileId("11");
        bo.setMessageType(List.of("1"));
        bo.setNotice("请补充");
        assertThatThrownBy(() -> service.backProcess(bo)).isInstanceOf(ServiceException.class).hasMessage("任务不存在！");

        when(taskMapper.selectById(9L)).thenReturn(task(9L, 100L));
        assertThatThrownBy(() -> service.backProcess(bo)).isInstanceOf(ServiceException.class).hasMessage("流程实例不存在");

        when(ctx.insService.getById(100L)).thenReturn(instance(100L, "finish", "3"));
        assertThatThrownBy(() -> service.backProcess(bo)).isInstanceOf(ServiceException.class).hasMessage("该单据已完成申请！");

        when(ctx.insService.getById(100L)).thenReturn(instance(100L, "waiting", "3"));
        when(commonService.applyNodeCode(10L)).thenReturn("start");
        service.backProcess(bo);
        ArgumentCaptor<FlowParams> params = ArgumentCaptor.forClass(FlowParams.class);
        verify(ctx.taskService).skip(eq(9L), params.capture());
        FlowParams p = params.getValue();
        assertThat(p.getNodeCode()).isEqualTo("start");
        assertThat(p.getSkipType()).isEqualTo("REJECT");
        assertThat(p.getFlowStatus()).isEqualTo("back");
        assertThat(p.getHisStatus()).isEqualTo("back");
        assertThat(p.getMessage()).isEqualTo("资料不全");
        assertThat(p.getHisTaskExt()).isEqualTo("11");
        assertThat(p.getVariable()).containsEntry("messageType", List.of("1")).containsEntry("messageNotice", "请补充");
        assertThat(p.isIgnore()).isFalse();

        bo.setNodeCode("approve1");
        service.backProcess(bo);
        verify(ctx.taskService, org.mockito.Mockito.times(2)).skip(eq(9L), params.capture());
        assertThat(params.getValue().getFlowStatus()).isEqualTo("waiting");
    }

    @Test
    @DisplayName("终止：任务不存在、单据已结束时拒绝；以终止状态结束流程（校验办理权限）")
    void terminate() {
        FlowTerminationBo bo = new FlowTerminationBo();
        bo.setTaskId(9L);
        bo.setComment("不需要了");
        assertThatThrownBy(() -> service.terminationTask(bo)).isInstanceOf(ServiceException.class).hasMessage("任务不存在！");

        when(ctx.taskService.getById(9L)).thenReturn(task(9L, 100L));
        when(ctx.insService.getById(100L)).thenReturn(instance(100L, "invalid", "3"));
        assertThatThrownBy(() -> service.terminationTask(bo)).isInstanceOf(ServiceException.class).hasMessage("该单据已作废！");

        when(ctx.insService.getById(100L)).thenReturn(instance(100L, "waiting", "3"));
        service.terminationTask(bo);
        ArgumentCaptor<FlowParams> params = ArgumentCaptor.forClass(FlowParams.class);
        verify(ctx.taskService).termination(eq(9L), params.capture());
        assertThat(params.getValue().getFlowStatus()).isEqualTo("termination");
        assertThat(params.getValue().getHisStatus()).isEqualTo("termination");
        assertThat(params.getValue().getMessage()).isEqualTo("不需要了");
        assertThat(params.getValue().isIgnore()).isFalse();
    }

    // ---------------------------------------------------------------- 节点

    @Test
    @DisplayName("可退回节点、下一节点：任务不存在时拒绝")
    void nodesOfMissingTask() {
        assertThatThrownBy(() -> service.getBackTaskNode(9L, "approve"))
            .isInstanceOf(ServiceException.class).hasMessage("任务不存在！");
        FlowNextNodeBo bo = new FlowNextNodeBo();
        bo.setTaskId(9L);
        assertThatThrownBy(() -> service.getNextNodeList(bo))
            .isInstanceOf(ServiceException.class).hasMessage("任务不存在！");
    }

    @Test
    @DisplayName("可退回节点：节点配置了固定退回节点时只返回它")
    void backNodesFixed() {
        when(taskMapper.selectById(9L)).thenReturn(task(9L, 100L));
        runningTask();
        ctx.loginAs(1L);
        FlowNode now = new FlowNode();
        now.setNodeCode("approve");
        now.setAnyNodeSkip("start");
        FlowNode start = new FlowNode();
        start.setNodeCode("start");
        when(ctx.nodeService.getByNodeCodes(List.of("approve"), 10L)).thenReturn(List.<Node>of(now));
        when(ctx.nodeService.getByNodeCodes(List.of("start"), 10L)).thenReturn(List.<Node>of(start));
        assertThat(service.getBackTaskNode(9L, "approve")).extracting(Node::getNodeCode).containsExactly("start");
    }

    @Test
    @DisplayName("可退回节点、下一节点：只有任务的办理人、发起人与任务管理员能查询")
    void nodesRequireReadAccess() {
        when(taskMapper.selectById(9L)).thenReturn(task(9L, 100L));
        runningTask();
        FlowNextNodeBo bo = new FlowNextNodeBo();
        bo.setTaskId(9L);
        assertThatThrownBy(() -> service.getBackTaskNode(9L, "approve")).isInstanceOf(NotPermissionException.class);
        assertThatThrownBy(() -> service.getNextNodeList(bo)).isInstanceOf(NotPermissionException.class);
    }

    @Test
    @DisplayName("流程是否结束：实例下没有运行中的任务")
    void taskEnd() {
        when(taskMapper.exists(any())).thenReturn(false);
        assertThat(service.isTaskEnd(100L)).isTrue();
        when(taskMapper.exists(any())).thenReturn(true);
        assertThat(service.isTaskEnd(100L)).isFalse();
    }

    @Test
    @DisplayName("按实例、按 ID 查任务与历史任务")
    void lookups() {
        when(taskMapper.selectList(any())).thenReturn(List.of(task(9L, 100L)));
        assertThat(service.selectByInstId(100L)).extracting(FlowTask::getId).containsExactly(9L);
        FlowHisTask his = new FlowHisTask();
        his.setId(20L);
        when(hisTaskMapper.selectOne(any())).thenReturn(his);
        assertThat(service.selectHisTaskById(20L)).isSameAs(his);
        FlowNode node = new FlowNode();
        when(nodeMapper.selectOne(any())).thenReturn(node);
    }

    // ---------------------------------------------------------------- 抄送

    @Test
    @DisplayName("抄送：没有抄送人时什么也不做；找不到办理产生的历史任务时拒绝")
    void copyChecks() {
        service.setCopy(task(9L, 100L), List.of());
        service.setCopy(task(9L, 100L), null);
        verifyNoInteractions(ctx.hisTaskService, commonService);

        FlowCopyBo copy = new FlowCopyBo();
        copy.setUserId(5L);
        copy.setNickName("张三");
        when(hisTaskMapper.selectList(any())).thenReturn(List.of());
        assertThatThrownBy(() -> service.setCopy(task(9L, 100L), List.of(copy)))
            .isInstanceOf(ServiceException.class).hasMessage("流程历史任务不存在，无法添加抄送记录");
    }

    @Test
    @DisplayName("抄送：生成一条抄送历史（新任务 ID、早于办理记录 1 秒），登记抄送人（类型 4），通知抄送人")
    void copy() {
        FlowHisTask his = new FlowHisTask();
        his.setTaskId(9L);
        his.setTargetNodeCode("finance");
        his.setTargetNodeName("财务审批");
        his.setUpdateTime(new Date(1_700_000_010_000L));
        when(hisTaskMapper.selectList(any())).thenReturn(List.of(his));
        HisTask created = new FlowHisTask();
        when(ctx.hisTaskService.setSkipHisTask(any(), any(), any())).thenReturn(created);
        when(userService.selectListByIds(any())).thenReturn(List.of(remoteUser(5L), remoteUser(6L)));
        FlowCopyBo a = new FlowCopyBo();
        a.setUserId(5L);
        a.setNickName("张三");
        FlowCopyBo b = new FlowCopyBo();
        b.setUserId(6L);
        b.setNickName("李四");
        FlowTask task = task(9L, 100L);

        service.setCopy(task, List.of(a, b));

        ArgumentCaptor<Task> copied = ArgumentCaptor.forClass(Task.class);
        ArgumentCaptor<Node> node = ArgumentCaptor.forClass(Node.class);
        ArgumentCaptor<FlowParams> params = ArgumentCaptor.forClass(FlowParams.class);
        verify(ctx.hisTaskService).setSkipHisTask(copied.capture(), node.capture(), params.capture());
        assertThat(copied.getValue().getId()).isEqualTo(555L);
        assertThat(copied.getValue().getNodeName()).isEqualTo("【抄送】部门审批");
        assertThat(node.getValue().getNodeCode()).isEqualTo("finance");
        assertThat(node.getValue().getNodeName()).isEqualTo("财务审批");
        assertThat(params.getValue().getSkipType()).isEqualTo("NONE");
        assertThat(params.getValue().getHisStatus()).isEqualTo("copy");
        assertThat(params.getValue().getMessage()).isEqualTo("【抄送给】张三,李四");
        verify(ctx.hisTaskService).save(created);
        assertThat(created.getCreateTime()).isEqualTo(new Date(1_700_000_009_000L));
        assertThat(created.getUpdateTime()).isEqualTo(new Date(1_700_000_009_000L));
        ArgumentCaptor<List<User>> users = ArgumentCaptor.forClass(List.class);
        verify(ctx.userService).saveBatch(users.capture());
        assertThat(users.getValue()).extracting(User::getProcessedBy).containsExactly("5", "6");
        assertThat(users.getValue()).extracting(User::getType).containsOnly("4");
        assertThat(users.getValue()).extracting(User::getAssociated).containsOnly(555L);
        verify(commonService).sendMessage(List.of("1"), "您收到一条新的流程抄送，请及时查看。", "单据抄送提醒",
            List.of(remoteUser(5L), remoteUser(6L)), "/task/taskCopyList");
    }

    // ---------------------------------------------------------------- 列表

    @Test
    @DisplayName("我的待办、已办、抄送按当前用户查询；全部待办、已办不限用户；按分类查询时包含下级分类")
    void pages() {
        Page<FlowTaskVo> waiting = new Page<>(1, 10);
        FlowTaskVo row = new FlowTaskVo();
        row.setId(9L);
        waiting.setRecords(new ArrayList<>(List.of(row)));
        waiting.setTotal(1);
        when(flwTaskMapper.getListRunTask(any(), any(), any(), any())).thenReturn(waiting);
        when(ctx.userService.getByAssociateds(anyList())).thenReturn(List.<User>of(flowUser(9L, "1", "1"), flowUser(9L, "2", "1")));
        when(categoryMapper.selectCategoryIdsByParentId(5L)).thenReturn(List.of(6L, 5L));
        FlowTaskBo bo = new FlowTaskBo();
        bo.setCategory("5");

        PageResult<FlowTaskVo> mine = service.pageByTaskWait(bo, new PageParam(1, 10));
        verify(flwTaskMapper).getListRunTask(any(), eq(bo), eq(List.of("6", "5")), eq("7"));
        assertThat(mine.getItems().getFirst().getAssigneeIds()).isEqualTo("1,2");

        service.pageByAllTaskWait(new FlowTaskBo(), new PageParam(1, 10));
        verify(flwTaskMapper).getListRunTask(any(), any(), isNull(), isNull());

        Page<FlowHisTaskVo> finished = new Page<>(1, 10);
        when(flwHisTaskMapper.getListFinishTask(any(), any(), any(), any())).thenReturn(finished);
        service.pageByTaskFinish(new FlowTaskBo(), new PageParam(1, 10));
        verify(flwHisTaskMapper).getListFinishTask(any(), any(), isNull(), eq("7"));
        service.pageByAllTaskFinish(new FlowTaskBo(), new PageParam(1, 10));
        verify(flwHisTaskMapper).getListFinishTask(any(), any(), isNull(), isNull());

        Page<FlowTaskVo> copies = new Page<>(1, 10);
        when(flwTaskMapper.getTaskCopyByPage(any(), any(), any(), any())).thenReturn(copies);
        service.pageByTaskCopy(new FlowTaskBo(), new PageParam(1, 10));
        verify(flwTaskMapper).getTaskCopyByPage(any(), any(), isNull(), eq("7"));
    }

    @Test
    @DisplayName("我的待办：没有登录用户时拒绝（401）")
    void pagesRequireLogin() {
        ctx.logout();
        ServiceException e = org.assertj.core.api.Assertions.catchThrowableOfType(ServiceException.class,
            () -> service.pageByTaskWait(new FlowTaskBo(), new PageParam(1, 10)));
        assertThat(e).isNotNull();
        assertThat(e.getCode()).isEqualTo(401);
        verify(flwTaskMapper, never()).getListRunTask(any(), any(), any(), any());
    }

}
