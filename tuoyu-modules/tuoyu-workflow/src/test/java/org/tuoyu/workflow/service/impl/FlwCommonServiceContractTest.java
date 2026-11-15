package org.tuoyu.workflow.service.impl;

import org.dromara.warm.flow.core.entity.Node;
import org.dromara.warm.flow.orm.entity.FlowNode;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import org.tuoyu.common.core.enums.BusinessStatusEnum;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.rpc.fallback.RemoteFallback;
import org.tuoyu.resource.api.RemoteMailService;
import org.tuoyu.resource.api.RemoteMessageService;
import org.tuoyu.resource.api.domain.RemotePushPayLoad;
import org.tuoyu.system.api.domain.vo.RemoteUserVo;
import org.tuoyu.workflow.service.IFlwTaskService;
import org.tuoyu.workflow.support.ServiceFactory;
import org.tuoyu.workflow.support.WorkflowTestContext;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("流程消息：通知办理人、发起人与申请人节点")
class FlwCommonServiceContractTest {

    private WorkflowTestContext ctx;
    private IFlwTaskService taskService;
    private RemoteMessageService messageService;
    private RemoteMailService mailService;
    private FlwCommonServiceImpl service;

    @BeforeEach
    void setUp() {
        taskService = mock(IFlwTaskService.class);
        ctx = WorkflowTestContext.open(taskService).loginAs(7L);
        messageService = mock(RemoteMessageService.class);
        mailService = mock(RemoteMailService.class);
        service = ServiceFactory.create(FlwCommonServiceImpl.class, messageService, mailService);
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    private static RemoteUserVo user(long id, String email) {
        RemoteUserVo vo = new RemoteUserVo();
        vo.setUserId(id);
        vo.setEmail(email);
        return vo;
    }

    @Test
    @DisplayName("按流程实例通知当前办理人：用不校验读取权限的内部查询取办理人，默认消息，跳转到我的待办")
    void notifiesCurrentHandlers() {
        FlowTask task = new FlowTask();
        task.setId(9L);
        when(taskService.selectByInstId(100L)).thenReturn(List.of(task));
        when(taskService.selectHandlersByTaskIds(List.of(9L))).thenReturn(List.of(user(1L, null)));

        service.sendMessage("请假", 100L, List.of("1"), null);

        verify(taskService, never()).currentTaskAllUser(anyList());
        ArgumentCaptor<RemotePushPayLoad> payload = ArgumentCaptor.forClass(RemotePushPayLoad.class);
        verify(messageService).publishMessagePayload(eq(List.of(1L)), payload.capture());
        assertThat(payload.getValue().getMessage()).isEqualTo("有新的【请假】单据已经提交至您，请您及时处理。");
        assertThat(payload.getValue().getPath()).isEqualTo("/task/taskWaiting");
        assertThat(payload.getValue().getType()).isEqualTo("message");
        assertThat(payload.getValue().getSource()).isEqualTo("workflow");
    }

    @Test
    @DisplayName("按流程实例通知：给出消息时使用它；没有消息类型、没有任务或没有办理人时不发送")
    void notifySkips() {
        FlowTask task = new FlowTask();
        task.setId(9L);
        when(taskService.selectByInstId(100L)).thenReturn(List.of(task));
        when(taskService.selectHandlersByTaskIds(List.of(9L))).thenReturn(List.of(user(1L, null)));
        service.sendMessage("请假", 100L, List.of("1"), "请处理");
        ArgumentCaptor<RemotePushPayLoad> payload = ArgumentCaptor.forClass(RemotePushPayLoad.class);
        verify(messageService).publishMessagePayload(anyList(), payload.capture());
        assertThat(payload.getValue().getMessage()).isEqualTo("请处理");

        service.sendMessage("请假", 100L, List.of(), null);
        service.sendMessage("请假", 100L, null, null);
        when(taskService.selectByInstId(200L)).thenReturn(List.of());
        service.sendMessage("请假", 200L, List.of("1"), null);
        FlowTask other = new FlowTask();
        other.setId(10L);
        when(taskService.selectByInstId(300L)).thenReturn(List.of(other));
        when(taskService.selectHandlersByTaskIds(List.of(10L))).thenReturn(List.of());
        service.sendMessage("请假", 300L, List.of("1"), null);
        verify(messageService).publishMessagePayload(anyList(), any());
    }

    @Test
    @DisplayName("按消息类型发送：站内信发给去重后的用户，邮件发到非空邮箱（逗号连接），短信与未知类型不调用远程服务")
    void sendByType() {
        List<RemoteUserVo> users = List.of(user(1L, "a@x.com"), user(1L, "a@x.com"), user(2L, ""), user(3L, null));

        service.sendMessage(List.of("1", "2", "3", "9"), "内容", "标题", users, "/task/taskCopyList");

        ArgumentCaptor<List<Long>> ids = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<RemotePushPayLoad> payload = ArgumentCaptor.forClass(RemotePushPayLoad.class);
        verify(messageService).publishMessagePayload(ids.capture(), payload.capture());
        assertThat(ids.getValue()).containsExactlyInAnyOrder(1L, 2L, 3L);
        assertThat(payload.getValue().getPath()).isEqualTo("/task/taskCopyList");
        assertThat(payload.getValue().getMessage()).isEqualTo("内容");
        verify(mailService).send("a@x.com", "标题", "内容");

        service.sendMessage(List.of("1"), "内容", "标题", List.of(), null);
        service.sendMessage(List.of(), "内容", "标题", users, null);
        verify(messageService).publishMessagePayload(anyList(), any());
    }

    @Test
    @DisplayName("消息只是通知：远程服务失败时不影响调用方，按名称计入降级")
    void failuresAreDegraded() {
        doThrow(new IllegalStateException("down")).when(messageService).publishMessagePayload(anyList(), any());
        doThrow(new IllegalStateException("down")).when(mailService).send(anyString(), anyString(), anyString());
        long messages = RemoteFallback.count("resource.message.workflow");
        long mails = RemoteFallback.count("resource.mail.workflow");

        assertThatCode(() -> service.sendMessage(List.of("1", "2"), "内容", "标题", List.of(user(1L, "a@x.com")), null))
            .doesNotThrowAnyException();

        assertThat(RemoteFallback.count("resource.message.workflow")).isEqualTo(messages + 1);
        assertThat(RemoteFallback.count("resource.mail.workflow")).isEqualTo(mails + 1);
    }

    @Test
    @DisplayName("结果通知：发给发起人，内容为“您发起的【流程名称】单据审批 + 状态描述”，跳转到我的发起；状态、消息类型、用户为空时不发送")
    void resultMessage() {
        service.sendResultMessage("请假", BusinessStatusEnum.FINISH, List.of("1"), List.of(user(3L, null)));
        ArgumentCaptor<RemotePushPayLoad> payload = ArgumentCaptor.forClass(RemotePushPayLoad.class);
        verify(messageService).publishMessagePayload(eq(List.of(3L)), payload.capture());
        assertThat(payload.getValue().getMessage()).isEqualTo("您发起的【请假】单据审批已完成。");
        assertThat(payload.getValue().getPath()).isEqualTo("/task/myDocument");

        service.sendResultMessage("请假", BusinessStatusEnum.BACK, List.of("1"), List.of(user(3L, null)));
        verify(messageService, org.mockito.Mockito.times(2)).publishMessagePayload(anyList(), payload.capture());
        assertThat(payload.getValue().getMessage()).isEqualTo("您发起的【请假】单据审批已退回。");
    }

    @Test
    @DisplayName("结果通知：状态、消息类型、用户为空时不发送")
    void resultMessageSkips() {
        service.sendResultMessage("请假", null, List.of("1"), List.of(user(3L, null)));
        service.sendResultMessage("请假", BusinessStatusEnum.BACK, List.of(), List.of(user(3L, null)));
        service.sendResultMessage("请假", BusinessStatusEnum.BACK, List.of("1"), List.of());
        verifyNoInteractions(messageService);
    }

    @Test
    @DisplayName("申请人节点：流程定义的第一个中间节点；没有时拒绝并说明原因")
    void applyNodeCode() {
        Node first = new FlowNode();
        first.setNodeCode("apply");
        when(ctx.nodeService.getFirstBetweenNode(eq(10L), any())).thenReturn(new ArrayList<>(List.of(first)));
        assertThat(service.applyNodeCode(10L)).isEqualTo("apply");

        when(ctx.nodeService.getFirstBetweenNode(eq(11L), any())).thenReturn(List.of());
        assertThatThrownBy(() -> service.applyNodeCode(11L))
            .isInstanceOf(ServiceException.class).hasMessage("流程定义缺少申请人节点，请检查流程定义配置");
    }

    @Test
    @DisplayName("在事务中发送的消息等提交之后才发出，回滚时不发出；没有事务时立即发出")
    void sentAfterCommit() {
        RecordingTransactionManager manager = new RecordingTransactionManager();
        TransactionTemplate transaction = new TransactionTemplate(manager);
        List<RemoteUserVo> users = List.of(user(1L, null));

        transaction.executeWithoutResult(status -> {
            service.sendMessage(List.of("1"), "内容", "标题", users, null);
            verifyNoInteractions(messageService);
        });
        verify(messageService).publishMessagePayload(eq(List.of(1L)), any());

        RemoteMessageService rollbackTarget = mock(RemoteMessageService.class);
        FlwCommonServiceImpl other = ServiceFactory.create(FlwCommonServiceImpl.class, rollbackTarget, mailService);
        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
            other.sendMessage(List.of("1"), "内容", "标题", users, null);
            throw new IllegalStateException("办理失败");
        })).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(rollbackTarget);
    }

    /**
     * 只记录状态的事务管理器（与流程事件的测试相同）
     */
    static class RecordingTransactionManager extends AbstractPlatformTransactionManager {

        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {
            // 不需要真实的资源
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
            // 不需要真实的资源
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
            // 不需要真实的资源
        }
    }

}
