package org.tuoyu.workflow.service.impl;

import cn.dev33.satoken.exception.NotPermissionException;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yomahub.liteflow.core.FlowExecutor;
import com.yomahub.liteflow.flow.LiteflowResponse;
import org.dromara.warm.flow.core.dto.FlowParams;
import org.dromara.warm.flow.core.entity.User;
import org.dromara.warm.flow.orm.entity.FlowDefinition;
import org.dromara.warm.flow.orm.entity.FlowHisTask;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.dromara.warm.flow.orm.entity.FlowUser;
import org.dromara.warm.flow.orm.mapper.FlowHisTaskMapper;
import org.dromara.warm.flow.orm.mapper.FlowInstanceMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.tuoyu.common.core.domain.PageResult;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.mybatis.core.page.PageParam;
import org.tuoyu.workflow.domain.bo.FlowCancelBo;
import org.tuoyu.workflow.domain.bo.FlowInstanceBo;
import org.tuoyu.workflow.domain.bo.FlowInvalidBo;
import org.tuoyu.workflow.domain.bo.FlowVariableBo;
import org.tuoyu.workflow.domain.context.InstanceDeleteContext;
import org.tuoyu.workflow.domain.vo.FlowHisTaskVo;
import org.tuoyu.workflow.domain.vo.FlowInstanceVo;
import org.tuoyu.workflow.mapper.FlwCategoryMapper;
import org.tuoyu.workflow.mapper.FlwInstanceMapper;
import org.tuoyu.workflow.service.IFlwTaskService;
import org.tuoyu.workflow.support.ServiceFactory;
import org.tuoyu.workflow.support.Tables;
import org.tuoyu.workflow.support.WorkflowTestContext;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("流程实例服务")
class FlwInstanceServiceContractTest {

    private WorkflowTestContext ctx;
    private FlowExecutor executor;
    private FlowHisTaskMapper hisTaskMapper;
    private FlowInstanceMapper instanceMapper;
    private IFlwTaskService taskService;
    private FlwInstanceMapper flwInstanceMapper;
    private FlwCategoryMapper categoryMapper;
    private FlwInstanceServiceImpl service;

    @BeforeAll
    static void tables() {
        Tables.register();
    }

    @BeforeEach
    void setUp() {
        executor = mock(FlowExecutor.class);
        ctx = WorkflowTestContext.open(executor).loginAs(7L);
        hisTaskMapper = mock(FlowHisTaskMapper.class);
        instanceMapper = mock(FlowInstanceMapper.class);
        taskService = mock(IFlwTaskService.class);
        flwInstanceMapper = mock(FlwInstanceMapper.class);
        categoryMapper = mock(FlwCategoryMapper.class);
        service = ServiceFactory.create(FlwInstanceServiceImpl.class, ctx.insService, ctx.defService, ctx.taskService,
            hisTaskMapper, instanceMapper, taskService, flwInstanceMapper, categoryMapper);

        when(instanceMapper.selectById(100L)).thenReturn(instance("waiting", "1", "{}"));
        when(hisTaskMapper.selectList(any())).thenReturn(List.of());
        when(taskService.selectByInstId(100L)).thenReturn(List.of());
        when(ctx.userService.getByAssociateds(anyList())).thenReturn(List.of());
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    private static FlowInstance instance(String status, String createBy, String variable) {
        FlowInstance instance = new FlowInstance();
        instance.setId(100L);
        instance.setDefinitionId(10L);
        instance.setBusinessId("B1");
        instance.setFlowStatus(status);
        instance.setCreateBy(createBy);
        instance.setVariable(variable);
        return instance;
    }

    private static FlowDefinition definition() {
        FlowDefinition definition = new FlowDefinition();
        definition.setId(10L);
        definition.setFlowCode("leave");
        definition.setFlowName("请假");
        definition.setVersion("2");
        definition.setFormCustom("N");
        definition.setFormPath("leave/form");
        definition.setCategory("11");
        return definition;
    }

    private static LiteflowResponse success() {
        LiteflowResponse response = new LiteflowResponse();
        response.setSuccess(true);
        return response;
    }

    // ---------------------------------------------------------------- 读取范围

    @Test
    @DisplayName("读取范围：与流程无关的普通用户不能查看；实例不存在时拒绝")
    void outsider() {
        assertThatThrownBy(() -> service.checkInstanceReadAccess(100L)).isInstanceOf(NotPermissionException.class);
        assertThatThrownBy(() -> service.checkInstanceReadAccess(404L))
            .isInstanceOf(ServiceException.class).hasMessage("流程实例获取失败!");
    }

    @Test
    @DisplayName("读取范围：发起人、办理过任务的人、当前任务或历史任务的办理关系人与抄送人可以查看")
    void participants() {
        ctx.loginAs(1L);
        assertThatCode(() -> service.checkInstanceReadAccess(100L)).doesNotThrowAnyException();

        ctx.loginAs(7L);
        FlowHisTask his = new FlowHisTask();
        his.setTaskId(5L);
        his.setApprover("7");
        when(hisTaskMapper.selectList(any())).thenReturn(List.of(his));
        assertThatCode(() -> service.checkInstanceReadAccess(100L)).doesNotThrowAnyException();

        his.setApprover("2");
        FlowTask task = new FlowTask();
        task.setId(9L);
        when(taskService.selectByInstId(100L)).thenReturn(List.of(task));
        FlowUser copy = new FlowUser();
        copy.setProcessedBy("7");
        copy.setType("4");
        copy.setAssociated(5L);
        when(ctx.userService.getByAssociateds(anyList())).thenAnswer(inv -> {
            List<Long> ids = inv.getArgument(0);
            assertThat(ids).containsExactlyInAnyOrder(9L, 5L);
            return List.<User>of(copy);
        });
        assertThatCode(() -> service.checkInstanceReadAccess(100L)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("读取范围：超级管理员与有流程实例或任务管理权限的人可以查看")
    void monitors() {
        for (String perm : new String[]{"workflow:instance:query", "workflow:instance:list", "workflow:task:list", "workflow:task:edit"}) {
            ctx.close();
            ctx = WorkflowTestContext.open(executor).loginAs(7L).grant(perm);
            assertThatCode(() -> service.checkInstanceReadAccess(100L)).as(perm).doesNotThrowAnyException();
        }
        ctx.close();
        ctx = WorkflowTestContext.open(executor).loginAsSuperAdmin();
        assertThatCode(() -> service.checkInstanceReadAccess(100L)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("读取范围：没有登录用户时拒绝（401）")
    void anonymous() {
        ctx.logout();
        ServiceException e = org.assertj.core.api.Assertions.catchThrowableOfType(ServiceException.class,
            () -> service.checkInstanceReadAccess(100L));
        assertThat(e).isNotNull();
        assertThat(e.getCode()).isEqualTo(401);
    }

    // ---------------------------------------------------------------- 审批记录

    @Test
    @DisplayName("审批记录：实例不存在、无权查看时拒绝；运行中的任务在前（状态 waiting、办理人为当前关联用户），历史任务在后")
    void hisTaskList() {
        assertThatThrownBy(() -> service.flowHisTaskList("B404")).isInstanceOf(ServiceException.class).hasMessage("流程实例获取失败!");
        when(instanceMapper.selectOne(any())).thenReturn(instance("waiting", "1", "{}"));
        assertThatThrownBy(() -> service.flowHisTaskList("B1")).isInstanceOf(NotPermissionException.class);

        ctx.loginAs(1L);
        FlowTask running = new FlowTask();
        running.setId(9L);
        running.setNodeName("部门审批");
        running.setCreateTime(new Date(1_700_000_000_000L));
        running.setUpdateTime(new Date(1_700_000_060_000L));
        when(taskService.selectByInstId(100L)).thenReturn(List.of(running));
        FlowUser a = new FlowUser();
        a.setAssociated(9L);
        a.setProcessedBy("5");
        FlowUser b = new FlowUser();
        b.setAssociated(9L);
        b.setProcessedBy("6");
        when(ctx.userService.getByAssociateds(anyList())).thenReturn(List.<User>of(a, b));
        FlowHisTask his = new FlowHisTask();
        his.setId(20L);
        his.setNodeName("申请人");
        his.setApprover("1");
        his.setFlowStatus("pass");
        when(hisTaskMapper.selectList(any())).thenReturn(List.of(his));

        Map<String, Object> result = service.flowHisTaskList("B1");

        assertThat(result.get("instanceId")).isEqualTo(100L);
        @SuppressWarnings("unchecked")
        List<FlowHisTaskVo> list = (List<FlowHisTaskVo>) result.get("list");
        assertThat(list).extracting(FlowHisTaskVo::getNodeName).containsExactly("部门审批", "申请人");
        assertThat(list.getFirst().getFlowStatus()).isEqualTo("waiting");
        assertThat(list.getFirst().getApprover()).isEqualTo("5,6");
        assertThat(list.getFirst().getUpdateTime()).isNull();
        assertThat(list.getFirst().getRunDuration()).isNull();
        assertThat(list.get(1).getFlowStatus()).isEqualTo("pass");
    }

    // ---------------------------------------------------------------- 变量

    @Test
    @DisplayName("修改变量：变量不存在时拒绝并说明原因，不写入")
    void updateUnknownVariable() {
        when(instanceMapper.selectById(200L)).thenReturn(instance("waiting", "1", "{\"days\":3}"));
        FlowVariableBo bo = new FlowVariableBo();
        bo.setInstanceId(200L);
        bo.setKey("amount");
        bo.setValue("1");
        assertThatThrownBy(() -> service.updateVariable(bo))
            .isInstanceOf(ServiceException.class).hasMessage("流程变量 amount 不存在，只能修改已有的变量");
        verify(instanceMapper, never()).updateById(any(FlowInstance.class));

        bo.setInstanceId(404L);
        assertThatThrownBy(() -> service.updateVariable(bo)).isInstanceOf(ServiceException.class).hasMessage("流程实例获取失败!");
    }

    /** 修改后保存的变量 JSON */
    private String update(String json, String key, String value) {
        FlowInstance target = instance("waiting", "1", json);
        when(instanceMapper.selectById(200L)).thenReturn(target);
        when(instanceMapper.updateById(any(FlowInstance.class))).thenReturn(1);
        FlowVariableBo bo = new FlowVariableBo();
        bo.setInstanceId(200L);
        bo.setKey(key);
        bo.setValue(value);
        service.updateVariable(bo);
        return target.getVariable().replace(" ", "");
    }

    @Test
    @DisplayName("修改变量：按变量原来的类型转换（整数、布尔、小数、字符串），其他变量不变")
    void updateKeepsType() {
        assertThat(update("{\"days\":3,\"name\":\"x\"}", "days", " 1200 ")).contains("\"days\":1200").contains("\"name\":\"x\"");
        assertThat(update("{\"pass\":false}", "pass", "TRUE")).contains("\"pass\":true");
        assertThat(update("{\"amount\":1.5}", "amount", "12.5")).contains("\"amount\":12.5");
        assertThat(update("{\"name\":\"x\"}", "name", "abc")).contains("\"name\":\"abc\"");
        assertThat(update("{\"code\":\"007\"}", "code", "008")).contains("\"code\":\"008\"");
    }

    @Test
    @DisplayName("修改变量：无法按原类型转换、不是简单的值时拒绝；没有更新到实例时拒绝")
    void updateRejects() {
        assertThatThrownBy(() -> update("{\"days\":3}", "days", "three"))
            .isInstanceOf(ServiceException.class).hasMessage("流程变量 days 的类型为 Integer，新值 three 无法转换");
        assertThatThrownBy(() -> update("{\"pass\":true}", "pass", "yes"))
            .isInstanceOf(ServiceException.class).hasMessage("流程变量 pass 的类型为 Boolean，新值 yes 无法转换");
        assertThatThrownBy(() -> update("{\"map\":{\"a\":1}}", "map", "x"))
            .isInstanceOf(ServiceException.class).hasMessage("流程变量 map 不是简单的值，不能在这里修改");
        assertThatThrownBy(() -> update("{\"list\":[1]}", "list", "x"))
            .isInstanceOf(ServiceException.class).hasMessage("流程变量 list 不是简单的值，不能在这里修改");

        when(instanceMapper.selectById(300L)).thenReturn(instance("waiting", "1", "{\"days\":3}"));
        when(instanceMapper.updateById(any(FlowInstance.class))).thenReturn(0);
        FlowVariableBo bo = new FlowVariableBo();
        bo.setInstanceId(300L);
        bo.setKey("days");
        bo.setValue("4");
        assertThatThrownBy(() -> service.updateVariable(bo)).isInstanceOf(ServiceException.class).hasMessage("流程实例获取失败!");
    }

    @Test
    @DisplayName("流程变量：键值列表与原始 JSON；实例不存在时拒绝")
    void instanceVariable() {
        when(instanceMapper.selectById(200L)).thenReturn(instance("waiting", "1", "{\"days\":3}"));
        Map<String, Object> result = service.instanceVariable(200L);
        assertThat(result.get("variable")).isEqualTo("{\"days\":3}");
        assertThat((List<Object>) result.get("variableList")).containsExactly((Object) Map.<String, Object>of("key", "days", "value", 3));
        assertThatThrownBy(() -> service.instanceVariable(404L)).isInstanceOf(ServiceException.class).hasMessage("流程实例获取失败!");
    }

    @Test
    @DisplayName("设置流程变量：合并到实例变量并保存；实例不存在时什么也不做")
    void setVariable() {
        FlowInstance target = instance("waiting", "1", "{}");
        when(ctx.insService.getById(100L)).thenReturn(target);
        service.setVariable(100L, Map.of("days", 3));
        verify(ctx.taskService).mergeVariable(target, Map.of("days", 3));
        verify(ctx.insService).updateById(target);
        service.setVariable(404L, Map.of("days", 3));
        verify(ctx.insService).updateById(any());
    }

    // ---------------------------------------------------------------- 删除

    @Test
    @DisplayName("按业务 ID 删除：执行 deleteInstanceChain，返回是否删除了实例")
    void deleteByBusinessIds() {
        AtomicReference<InstanceDeleteContext> seen = new AtomicReference<>();
        when(executor.execute2Resp(eq("deleteInstanceChain"), isNull(), any(Object.class))).thenAnswer(inv -> {
            InstanceDeleteContext context = inv.getArgument(2);
            seen.set(context);
            context.setResult(true);
            return success();
        });
        assertThat(service.deleteByBusinessIds(List.of("B1"))).isTrue();
        assertThat(seen.get().getBusinessIds()).containsExactly("B1");
        assertThat(seen.get().isHistory()).isFalse();
    }

    @Test
    @DisplayName("按实例 ID 删除：没有实例时提示实例不存在；有实例但没有删除时提示删除失败")
    void deleteByInstanceIds() {
        when(executor.execute2Resp(eq("deleteInstanceChain"), isNull(), any(Object.class))).thenReturn(success());
        assertThatThrownBy(() -> service.deleteByInstanceIds(List.of(100L)))
            .isInstanceOf(ServiceException.class).hasMessage("流程实例获取失败!");

        when(executor.execute2Resp(eq("deleteInstanceChain"), isNull(), any(Object.class))).thenAnswer(inv -> {
            InstanceDeleteContext context = inv.getArgument(2);
            context.setFlowInstances(List.of(instance("waiting", "7", "{}")));
            return success();
        });
        assertThatThrownBy(() -> service.deleteHisByInstanceIds(List.of(100L)))
            .isInstanceOf(ServiceException.class).hasMessage("删除流程实例失败");

        AtomicReference<InstanceDeleteContext> seen = new AtomicReference<>();
        when(executor.execute2Resp(eq("deleteInstanceChain"), isNull(), any(Object.class))).thenAnswer(inv -> {
            InstanceDeleteContext context = inv.getArgument(2);
            seen.set(context);
            context.setResult(true);
            return success();
        });
        service.deleteHisByInstanceIds(List.of(100L));
        assertThat(seen.get().isHistory()).isTrue();
        assertThat(seen.get().getInstanceIds()).containsExactly(100L);
        service.deleteByInstanceIds(List.of(100L));
        assertThat(seen.get().isHistory()).isFalse();
    }

    // ---------------------------------------------------------------- 撤销、作废、激活

    @Test
    @DisplayName("撤销：实例、定义不存在时拒绝；只有发起人与超级管理员能撤销；按单据状态校验；以撤销状态收回（忽略办理权限）")
    void cancel() {
        FlowCancelBo bo = new FlowCancelBo();
        bo.setBusinessId("B1");
        bo.setMessage("填错了");
        assertThatThrownBy(() -> service.cancelProcessApply(bo)).isInstanceOf(ServiceException.class).hasMessage("流程实例获取失败!");

        when(instanceMapper.selectOne(any())).thenReturn(instance("waiting", "3", "{}"));
        assertThatThrownBy(() -> service.cancelProcessApply(bo)).isInstanceOf(ServiceException.class).hasMessage("流程定义不存在!");

        when(ctx.defService.getById(10L)).thenReturn(definition());
        assertThatThrownBy(() -> service.cancelProcessApply(bo)).isInstanceOf(ServiceException.class).hasMessage("权限不足，无法撤销流程!");

        ctx.loginAs(3L);
        when(instanceMapper.selectOne(any())).thenReturn(instance("finish", "3", "{}"));
        assertThatThrownBy(() -> service.cancelProcessApply(bo)).isInstanceOf(ServiceException.class).hasMessage("该单据已完成申请！");

        when(instanceMapper.selectOne(any())).thenReturn(instance("waiting", "3", "{}"));
        service.cancelProcessApply(bo);
        ArgumentCaptor<FlowParams> params = ArgumentCaptor.forClass(FlowParams.class);
        verify(ctx.taskService).revoke(eq(100L), params.capture());
        assertThat(params.getValue().getMessage()).isEqualTo("填错了");
        assertThat(params.getValue().getFlowStatus()).isEqualTo("cancel");
        assertThat(params.getValue().getHisStatus()).isEqualTo("cancel");
        assertThat(params.getValue().getHandler()).isEqualTo("3");
        assertThat(params.getValue().isIgnore()).isTrue();

        ctx.loginAsSuperAdmin();
        service.cancelProcessApply(bo);
        verify(ctx.taskService, org.mockito.Mockito.times(2)).revoke(eq(100L), any(FlowParams.class));
    }

    @Test
    @DisplayName("撤销：实例没有发起人时，普通用户不能撤销（拒绝而不是空指针）")
    void cancelWithoutInitiator() {
        when(instanceMapper.selectOne(any())).thenReturn(instance("waiting", null, "{}"));
        when(ctx.defService.getById(10L)).thenReturn(definition());
        FlowCancelBo bo = new FlowCancelBo();
        bo.setBusinessId("B1");
        assertThatThrownBy(() -> service.cancelProcessApply(bo)).isInstanceOf(ServiceException.class).hasMessage("权限不足，无法撤销流程!");
    }

    @Test
    @DisplayName("作废：按单据状态校验；以作废状态结束全部任务（忽略办理权限）")
    void invalid() {
        FlowInvalidBo bo = new FlowInvalidBo();
        bo.setId(100L);
        bo.setComment("重复提交");
        when(ctx.insService.getById(100L)).thenReturn(instance("termination", "3", "{}"));
        assertThatThrownBy(() -> service.processInvalid(bo)).isInstanceOf(ServiceException.class).hasMessage("该单据已终止！");

        when(ctx.insService.getById(100L)).thenReturn(instance("waiting", "3", "{}"));
        service.processInvalid(bo);
        ArgumentCaptor<FlowParams> params = ArgumentCaptor.forClass(FlowParams.class);
        verify(ctx.taskService).terminationByInsId(eq(100L), params.capture());
        assertThat(params.getValue().getFlowStatus()).isEqualTo("invalid");
        assertThat(params.getValue().getHisStatus()).isEqualTo("invalid");
        assertThat(params.getValue().getMessage()).isEqualTo("重复提交");
        assertThat(params.getValue().isIgnore()).isTrue();
    }

    @Test
    @DisplayName("激活、挂起：引擎没有更新时说明是哪种操作失败")
    void active() {
        when(ctx.insService.active(100L)).thenReturn(true);
        assertThatCode(() -> service.active(100L, true)).doesNotThrowAnyException();
        assertThatThrownBy(() -> service.active(100L, false))
            .isInstanceOf(ServiceException.class).hasMessage("挂起流程实例失败，实例未更新");
        assertThatThrownBy(() -> service.active(101L, true))
            .isInstanceOf(ServiceException.class).hasMessage("激活流程实例失败，实例未更新");
    }

    // ---------------------------------------------------------------- 查询

    @Test
    @DisplayName("按业务 ID 查详情：实例、定义不存在时拒绝；带上流程定义的名称、编码、版本、表单与分类")
    void queryByBusinessId() {
        assertThatThrownBy(() -> service.queryByBusinessId("B1")).isInstanceOf(ServiceException.class).hasMessage("流程实例获取失败!");
        when(instanceMapper.selectOne(any())).thenReturn(instance("waiting", "3", "{}"));
        assertThatThrownBy(() -> service.queryByBusinessId("B1")).isInstanceOf(ServiceException.class).hasMessage("流程定义不存在!");
        when(ctx.defService.getById(10L)).thenReturn(definition());
        FlowInstanceVo vo = service.queryByBusinessId("B1");
        assertThat(vo.getId()).isEqualTo(100L);
        assertThat(vo.getBusinessId()).isEqualTo("B1");
        assertThat(vo.getFlowName()).isEqualTo("请假");
        assertThat(vo.getFlowCode()).isEqualTo("leave");
        assertThat(vo.getVersion()).isEqualTo("2");
        assertThat(vo.getFormCustom()).isEqualTo("N");
        assertThat(vo.getFormPath()).isEqualTo("leave/form");
        assertThat(vo.getCategory()).isEqualTo("11");
    }

    @Test
    @DisplayName("按任务查实例：运行中的任务取其实例，已办理的任务按历史任务取实例，都没有时为 null")
    void selectByTaskId() {
        FlowTask task = new FlowTask();
        task.setInstanceId(100L);
        when(ctx.taskService.getById(9L)).thenReturn(task);
        assertThat(service.selectByTaskId(9L).getId()).isEqualTo(100L);
        FlowHisTask his = new FlowHisTask();
        his.setInstanceId(100L);
        when(taskService.selectHisTaskById(20L)).thenReturn(his);
        assertThat(service.selectByTaskId(20L).getId()).isEqualTo(100L);
        assertThat(service.selectByTaskId(404L)).isNull();
    }

    @Test
    @DisplayName("实例列表：运行中、已结束、我发起的（按当前用户）；按分类查询时包含下级分类")
    void lists() {
        Page<FlowInstanceVo> page = new Page<>(1, 10);
        FlowInstanceVo row = new FlowInstanceVo();
        row.setId(100L);
        page.setRecords(List.of(row));
        page.setTotal(1);
        when(flwInstanceMapper.selectInstanceList(any(), any())).thenReturn(page);
        when(categoryMapper.selectCategoryIdsByParentId(5L)).thenReturn(List.of(6L, 5L));
        FlowInstanceBo bo = new FlowInstanceBo();
        bo.setCategory("5");

        PageResult<FlowInstanceVo> running = service.selectRunningInstanceList(bo, new PageParam(1, 10));
        assertThat(running.getItems()).extracting(FlowInstanceVo::getId).containsExactly(100L);
        verify(categoryMapper).selectCategoryIdsByParentId(5L);
        assertThat(service.selectFinishInstanceList(new FlowInstanceBo(), new PageParam(1, 10)).getTotal()).isEqualTo(1L);
        assertThat(service.selectCurrentInstanceList(new FlowInstanceBo(), new PageParam(1, 10)).getTotal()).isEqualTo(1L);

        ctx.logout();
        assertThatThrownBy(() -> service.selectCurrentInstanceList(new FlowInstanceBo(), new PageParam(1, 10)))
            .isInstanceOf(ServiceException.class);
    }

    @Test
    @DisplayName("按业务 ID、实例 ID 取实例；更新流程状态")
    void lookups() {
        FlowInstance found = instance("waiting", "3", "{}");
        when(instanceMapper.selectOne(any())).thenReturn(found);
        assertThat(service.selectInstByBusinessId("B1")).isSameAs(found);
        assertThat(service.selectInstById(100L).getId()).isEqualTo(100L);
        when(instanceMapper.selectByIds(any())).thenReturn(List.of(found));
        assertThat(service.selectInstListByIdList(List.of(100L))).containsExactly(found);
        service.updateStatus(100L, "finish");
        verify(instanceMapper).update(any());
    }

}
