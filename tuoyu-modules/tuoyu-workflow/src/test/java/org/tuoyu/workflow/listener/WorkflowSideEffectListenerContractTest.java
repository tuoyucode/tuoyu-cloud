package org.tuoyu.workflow.listener;

import org.dromara.warm.flow.orm.entity.FlowTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.tuoyu.common.core.enums.BusinessStatusEnum;
import org.tuoyu.system.api.RemoteUserService;
import org.tuoyu.system.api.domain.vo.RemoteUserVo;
import org.tuoyu.workflow.domain.bo.FlowCopyBo;
import org.tuoyu.workflow.event.WorkflowCopyEvent;
import org.tuoyu.workflow.event.WorkflowResultMessageEvent;
import org.tuoyu.workflow.event.WorkflowTaskMessageEvent;
import org.tuoyu.workflow.service.IFlwCommonService;
import org.tuoyu.workflow.service.IFlwTaskService;
import org.tuoyu.workflow.support.ServiceFactory;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("工作流内部事件：抄送、待办消息、结果消息")
class WorkflowSideEffectListenerContractTest {

    private IFlwTaskService taskService;
    private IFlwCommonService commonService;
    private RemoteUserService userService;
    private WorkflowSideEffectListener listener;

    @BeforeEach
    void setUp() {
        taskService = mock(IFlwTaskService.class);
        commonService = mock(IFlwCommonService.class);
        userService = mock(RemoteUserService.class);
        listener = ServiceFactory.create(WorkflowSideEffectListener.class, taskService, commonService, userService);
    }

    @Test
    @DisplayName("事件对象：列表复制为不可修改的副本，为空时原样保留")
    void eventsCopyLists() {
        List<String> types = new ArrayList<>(List.of("1"));
        WorkflowTaskMessageEvent task = new WorkflowTaskMessageEvent("请假", 100L, types, "请处理");
        types.add("2");
        assertThat(task.messageType()).containsExactly("1");
        assertThatThrownBy(() -> task.messageType().add("3")).isInstanceOf(UnsupportedOperationException.class);
        assertThat(new WorkflowTaskMessageEvent("请假", 100L, null, null).messageType()).isNull();

        WorkflowResultMessageEvent result = new WorkflowResultMessageEvent("请假", "finish", "3", new ArrayList<>(List.of("1")));
        assertThatThrownBy(() -> result.messageType().add("3")).isInstanceOf(UnsupportedOperationException.class);
        assertThat(new WorkflowResultMessageEvent("请假", "finish", "3", List.of()).messageType()).isEmpty();

        FlowCopyBo copy = new FlowCopyBo();
        WorkflowCopyEvent copyEvent = new WorkflowCopyEvent(new FlowTask(), new ArrayList<>(List.of(copy)));
        assertThatThrownBy(() -> copyEvent.flowCopyList().add(copy)).isInstanceOf(UnsupportedOperationException.class);
        assertThat(new WorkflowCopyEvent(null, null).flowCopyList()).isNull();
    }

    @Test
    @DisplayName("抄送事件：交给任务服务登记抄送")
    void copy() {
        FlowTask task = new FlowTask();
        FlowCopyBo copy = new FlowCopyBo();
        listener.handleCopy(new WorkflowCopyEvent(task, List.of(copy)));
        verify(taskService).setCopy(task, List.of(copy));
    }

    @Test
    @DisplayName("待办消息事件：按流程实例通知当前办理人")
    void taskMessage() {
        listener.handleTaskMessage(new WorkflowTaskMessageEvent("请假", 100L, List.of("1"), "请处理"));
        verify(commonService).sendMessage("请假", 100L, List.of("1"), "请处理");
    }

    @Test
    @DisplayName("结果消息事件：只处理已完成、已退回；发起人存在时通知，未指定消息类型时用站内信")
    void resultMessage() {
        RemoteUserVo initiator = new RemoteUserVo();
        initiator.setUserId(3L);
        when(userService.selectListByIds(any())).thenReturn(List.of(initiator));

        listener.handleResultMessage(new WorkflowResultMessageEvent("请假", "finish", "3", null));
        verify(commonService).sendResultMessage("请假", BusinessStatusEnum.FINISH, List.of("1"), List.of(initiator));

        listener.handleResultMessage(new WorkflowResultMessageEvent("请假", "back", "3", List.of("2")));
        verify(commonService).sendResultMessage("请假", BusinessStatusEnum.BACK, List.of("2"), List.of(initiator));
    }

    @Test
    @DisplayName("结果消息事件：其他状态、发起人不是数字或不存在时不发送")
    void resultMessageSkips() {
        listener.handleResultMessage(new WorkflowResultMessageEvent("请假", "invalid", "3", null));
        listener.handleResultMessage(new WorkflowResultMessageEvent("请假", "finish", "abc", null));
        listener.handleResultMessage(new WorkflowResultMessageEvent("请假", "finish", null, null));
        verifyNoInteractions(commonService);
        when(userService.selectListByIds(any())).thenReturn(List.of());
        listener.handleResultMessage(new WorkflowResultMessageEvent("请假", "finish", "3", null));
        verifyNoInteractions(commonService);
    }

}
