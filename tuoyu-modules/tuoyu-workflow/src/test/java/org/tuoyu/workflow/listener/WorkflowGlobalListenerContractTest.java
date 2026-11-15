package org.tuoyu.workflow.listener;

import org.dromara.warm.flow.core.dto.FlowParams;
import org.dromara.warm.flow.core.entity.Instance;
import org.dromara.warm.flow.core.entity.Task;
import org.dromara.warm.flow.core.listener.ListenerVariable;
import org.dromara.warm.flow.orm.entity.FlowDefinition;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.dromara.warm.flow.orm.entity.FlowNode;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.tuoyu.system.api.RemoteUserService;
import org.tuoyu.workflow.domain.bo.FlowCopyBo;
import org.tuoyu.workflow.domain.vo.NodeExtVo;
import org.tuoyu.workflow.event.WorkflowCopyEvent;
import org.tuoyu.workflow.event.WorkflowResultMessageEvent;
import org.tuoyu.workflow.event.WorkflowTaskMessageEvent;
import org.tuoyu.workflow.handler.FlowProcessEventHandler;
import org.tuoyu.workflow.service.IFlwCommonService;
import org.tuoyu.workflow.service.IFlwInstanceService;
import org.tuoyu.workflow.service.IFlwNodeExtService;
import org.tuoyu.workflow.service.IFlwTaskService;
import org.tuoyu.workflow.support.ServiceFactory;
import org.tuoyu.workflow.support.WorkflowTestContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("全局流程监听：分派办理人、流程事件、抄送与消息")
class WorkflowGlobalListenerContractTest {

    private WorkflowTestContext ctx;
    private IFlwTaskService taskService;
    private IFlwInstanceService instanceService;
    private FlowProcessEventHandler eventHandler;
    private IFlwCommonService commonService;
    private IFlwNodeExtService nodeExtService;
    private RemoteUserService userService;
    private WorkflowGlobalListener listener;

    @BeforeEach
    void setUp() {
        ctx = WorkflowTestContext.open().loginAs(7L);
        taskService = mock(IFlwTaskService.class);
        instanceService = mock(IFlwInstanceService.class);
        eventHandler = mock(FlowProcessEventHandler.class);
        commonService = mock(IFlwCommonService.class);
        nodeExtService = mock(IFlwNodeExtService.class);
        userService = mock(RemoteUserService.class);
        listener = ServiceFactory.create(WorkflowGlobalListener.class, taskService, instanceService, eventHandler,
            commonService, nodeExtService, userService);
        when(commonService.applyNodeCode(10L)).thenReturn("apply");
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    private static FlowDefinition definition() {
        FlowDefinition definition = new FlowDefinition();
        definition.setId(10L);
        definition.setFlowCode("leave");
        definition.setFlowName("请假");
        return definition;
    }

    private static FlowInstance instance(String status) {
        FlowInstance instance = new FlowInstance();
        instance.setId(100L);
        instance.setBusinessId("B1");
        instance.setCreateBy("3");
        instance.setFlowStatus(status);
        return instance;
    }

    private static FlowTask task(long id, String nodeCode) {
        FlowTask task = new FlowTask();
        task.setId(id);
        task.setInstanceId(100L);
        task.setNodeCode(nodeCode);
        return task;
    }

    private ListenerVariable finishVariable(Instance instance, Task task, List<Task> nextTasks, FlowParams params) {
        ListenerVariable variable = new ListenerVariable();
        variable.setDefinition(definition());
        variable.setInstance(instance);
        variable.setTask(task);
        variable.setNextTasks(nextTasks);
        variable.setFlowParams(params);
        return variable;
    }

    private static FlowCopyBo copy(long userId) {
        FlowCopyBo bo = new FlowCopyBo();
        bo.setUserId(userId);
        return bo;
    }

    // ---------------------------------------------------------------- start

    @Test
    @DisplayName("开始办理：节点配置的抄送人作为默认值（本次办理已给出抄送名单时不覆盖），节点的自定义参数写入变量")
    void startAppliesNodeExt() {
        NodeExtVo ext = new NodeExtVo();
        ext.setCopySettings(Set.of("5"));
        ext.setVariables(Map.of("level", "2"));
        when(nodeExtService.parseNodeExt(eq("[ext]"), anyMap())).thenReturn(ext);
        when(userService.selectUserNicksByIds(any())).thenReturn(Map.of(5L, "张三"));
        FlowNode node = new FlowNode();
        node.setExt("[ext]");

        Map<String, Object> variables = new HashMap<>();
        variables.put("days", 3);
        ListenerVariable lv = new ListenerVariable();
        lv.setNode(node);
        lv.setVariable(variables);
        listener.start(lv);
        @SuppressWarnings("unchecked")
        List<FlowCopyBo> copies = (List<FlowCopyBo>) variables.get("flowCopyList");
        assertThat(copies).extracting(FlowCopyBo::getUserId).containsExactly(5L);
        assertThat(copies).extracting(FlowCopyBo::getNickName).containsExactly("张三");
        assertThat(variables).containsEntry("level", "2");

        Map<String, Object> explicit = new HashMap<>();
        explicit.put("flowCopyList", List.of());
        ListenerVariable lv2 = new ListenerVariable();
        lv2.setNode(node);
        lv2.setVariable(explicit);
        listener.start(lv2);
        assertThat(explicit.get("flowCopyList")).isEqualTo(List.of());
    }

    @Test
    @DisplayName("开始办理：节点没有扩展属性时不做任何事")
    void startWithoutExt() {
        FlowNode node = new FlowNode();
        Map<String, Object> variables = new HashMap<>();
        ListenerVariable lv = new ListenerVariable();
        lv.setNode(node);
        lv.setVariable(variables);
        listener.start(lv);
        assertThat(variables).isEmpty();
        verify(nodeExtService, never()).parseNodeExt(any(), any());
    }

    // ---------------------------------------------------------------- assignment

    @Test
    @DisplayName("分派：申请人节点的办理人为发起人；办理时“pass:节点编码”指定的办理人用一次后删除，退回时“back:节点编码”保留")
    void assignment() {
        Map<String, Object> variables = new HashMap<>();
        variables.put("pass:b", "5,6");
        variables.put("back:c", "8");
        FlowTask apply = task(1L, "apply");
        FlowTask b = task(2L, "b");
        ListenerVariable lv = new ListenerVariable();
        lv.setDefinition(definition());
        lv.setInstance(instance("waiting"));
        lv.setVariable(variables);
        lv.setNextTasks(new ArrayList<>(List.of(apply, b)));
        lv.setFlowParams(FlowParams.build().hisStatus("pass"));

        listener.assignment(lv);

        assertThat(apply.getPermissionList()).containsExactly("3");
        assertThat(b.getPermissionList()).containsExactly("5", "6");
        assertThat(variables).doesNotContainKey("pass:b");
        verify(ctx.insService).removeVariables(100L, "pass:b");

        FlowTask c = task(3L, "c");
        ListenerVariable back = new ListenerVariable();
        back.setDefinition(definition());
        back.setInstance(instance("waiting"));
        back.setVariable(variables);
        back.setNextTasks(new ArrayList<>(List.of(c)));
        back.setFlowParams(FlowParams.build().hisStatus("back"));
        listener.assignment(back);
        assertThat(c.getPermissionList()).containsExactly("8");
        assertThat(variables).containsEntry("back:c", "8");
    }

    // ---------------------------------------------------------------- finish

    @Test
    @DisplayName("完成：申请人提交时发布 submit=true 的流程事件，参数为办理变量")
    void finishSubmit() {
        Map<String, Object> vars = new HashMap<>();
        vars.put("submit", true);
        FlowInstance instance = instance("back");
        listener.finish(finishVariable(instance, task(1L, "apply"), List.of(task(2L, "b")),
            FlowParams.build().hisStatus("pass").variable(vars)));

        verify(eventHandler).processHandler("leave", instance, "back", vars, true);
        verify(eventHandler).processTaskHandler(eq("leave"), same(instance), any(Task.class), anyMap());
    }

    @Test
    @DisplayName("完成：流程中间节点办理后，不发布流程状态事件；为每个新任务发布任务事件；发布抄送与待办消息事件并清除这些一次性变量")
    void finishMiddle() {
        when(taskService.isTaskEnd(100L)).thenReturn(false);
        Map<String, Object> vars = new HashMap<>();
        vars.put("flowCopyList", List.of(copy(5L)));
        vars.put("messageType", List.of("1"));
        vars.put("messageNotice", "请处理");
        FlowInstance instance = instance("waiting");
        Task done = task(1L, "a");
        FlowParams params = FlowParams.build().hisStatus("pass").variable(vars).handler("7").message("同意").hisTaskExt("11");

        listener.finish(finishVariable(instance, done, List.of(task(2L, "b"), task(3L, "c")), params));

        verify(eventHandler, never()).processHandler(anyString(), any(), anyString(), anyMap(), anyBoolean());
        ArgumentCaptor<Map<String, Object>> taskParams = ArgumentCaptor.forClass(Map.class);
        verify(eventHandler, org.mockito.Mockito.times(2)).processTaskHandler(eq("leave"), same(instance), any(Task.class), taskParams.capture());
        assertThat(taskParams.getValue()).containsEntry("handler", "7").containsEntry("message", "同意").containsEntry("hisTaskExt", "11");
        assertThat(ctx.events(WorkflowCopyEvent.class)).singleElement().satisfies(e -> {
            assertThat(e.task()).isSameAs(done);
            assertThat(e.flowCopyList()).extracting(FlowCopyBo::getUserId).containsExactly(5L);
        });
        assertThat(ctx.events(WorkflowTaskMessageEvent.class)).singleElement().satisfies(e -> {
            assertThat(e.flowName()).isEqualTo("请假");
            assertThat(e.instanceId()).isEqualTo(100L);
            assertThat(e.messageType()).containsExactly("1");
            assertThat(e.notice()).isEqualTo("请处理");
        });
        verify(ctx.insService).removeVariables(100L, "flowCopyList", "messageType", "messageNotice", "submit");
    }

    @Test
    @DisplayName("完成：最后一个任务办理后把流程标记为已完成，发布 finish 流程事件与给发起人的结果消息事件")
    void finishLast() {
        when(taskService.isTaskEnd(100L)).thenReturn(true);
        Map<String, Object> vars = new HashMap<>();
        vars.put("messageType", List.of("2"));
        FlowInstance instance = instance("waiting");
        FlowParams params = FlowParams.build().hisStatus("pass").variable(vars).handler("7").message("同意");

        listener.finish(finishVariable(instance, task(1L, "a"), List.of(), params));

        verify(instanceService).updateStatus(100L, "finish");
        ArgumentCaptor<Map<String, Object>> eventParams = ArgumentCaptor.forClass(Map.class);
        verify(eventHandler).processHandler(eq("leave"), same(instance), eq("finish"), eventParams.capture(), eq(false));
        assertThat(eventParams.getValue()).containsEntry("message", "同意").containsEntry("handler", "7");
        assertThat(ctx.events(WorkflowResultMessageEvent.class)).singleElement().satisfies(e -> {
            assertThat(e.flowName()).isEqualTo("请假");
            assertThat(e.status()).isEqualTo("finish");
            assertThat(e.createBy()).isEqualTo("3");
            assertThat(e.messageType()).containsExactly("2");
        });
    }

    @Test
    @DisplayName("完成：退回到申请人节点时把流程标记为已退回，发布 back 流程事件与结果消息，不再发送待办消息")
    void finishBackToApplicant() {
        when(taskService.isTaskEnd(100L)).thenReturn(false);
        Map<String, Object> vars = new HashMap<>();
        vars.put("messageType", List.of("1"));
        FlowInstance instance = instance("waiting");
        FlowParams params = FlowParams.build().hisStatus("back").variable(vars);

        listener.finish(finishVariable(instance, task(2L, "b"), List.of(task(3L, "apply")), params));

        verify(eventHandler).processHandler(eq("leave"), same(instance), eq("back"), anyMap(), eq(false));
        assertThat(instance.getFlowStatus()).isEqualTo("back");
        verify(ctx.insService).updateById(instance);
        assertThat(ctx.events(WorkflowResultMessageEvent.class)).singleElement()
            .satisfies(e -> assertThat(e.status()).isEqualTo("back"));
        assertThat(ctx.events(WorkflowTaskMessageEvent.class)).isEmpty();
    }

    @Test
    @DisplayName("完成：流程已撤销、作废等初始状态时按该状态发布流程事件")
    void finishInitialState() {
        FlowInstance instance = instance("invalid");
        listener.finish(finishVariable(instance, task(2L, "b"), List.of(), FlowParams.build().hisStatus("invalid")));
        verify(eventHandler).processHandler(eq("leave"), same(instance), eq("invalid"), anyMap(), eq(false));
        verify(taskService, never()).isTaskEnd(any());
        assertThat(ctx.events(WorkflowResultMessageEvent.class)).isEmpty();
    }

    @Test
    @DisplayName("完成：没有办理参数时只发布任务事件；不是办理或退回时不处理抄送与消息")
    void finishWithoutParams() {
        when(taskService.isTaskEnd(100L)).thenReturn(false);
        FlowInstance instance = instance("waiting");
        listener.finish(finishVariable(instance, task(1L, "a"), List.of(task(2L, "b")), null));
        verify(eventHandler).processTaskHandler(eq("leave"), same(instance), any(Task.class), anyMap());
        verify(ctx.insService, never()).removeVariables(any(), any(String[].class));

        Map<String, Object> vars = new HashMap<>();
        vars.put("flowCopyList", List.of(copy(5L)));
        listener.finish(finishVariable(instance, task(1L, "a"), List.of(), FlowParams.build().hisStatus("transfer").variable(vars)));
        assertThat(ctx.events(WorkflowCopyEvent.class)).isEmpty();
    }

}
