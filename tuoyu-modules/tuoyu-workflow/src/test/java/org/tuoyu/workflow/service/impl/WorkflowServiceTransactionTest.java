package org.tuoyu.workflow.service.impl;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.workflow.api.domain.RemoteStartProcess;
import org.tuoyu.workflow.api.domain.RemoteStartProcessReturn;
import org.tuoyu.workflow.service.IFlwInstanceService;
import org.tuoyu.workflow.service.IFlwTaskService;
import org.tuoyu.workflow.service.WorkflowService;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 启动并提交（业务模块发起审批）：启动流程与办理申请人任务在同一个事务中，办理失败时启动一起回滚。
 * 被测类由 Spring 创建，事务由容器的事务代理开启。
 */
@DisplayName("启动并提交：启动与办理第一个任务在同一个事务中")
class WorkflowServiceTransactionTest {

    private AnnotationConfigApplicationContext context;
    private RecordingTransactionManager manager;
    private IFlwTaskService taskService;
    private WorkflowService service;
    private final List<String> seen = new ArrayList<>();

    @BeforeEach
    void setUp() {
        taskService = mock(IFlwTaskService.class);
        context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources()
            .addFirst(new MapPropertySource("test", Map.of("warm-flow.enabled", "true")));
        context.getBeanFactory().registerSingleton("flwTaskService", taskService);
        context.getBeanFactory().registerSingleton("flwInstanceService", mock(IFlwInstanceService.class));
        // 容器中的其他服务（被测类不一定使用）
        context.getBeanFactory().registerSingleton("flwDefinitionService",
            mock(org.tuoyu.workflow.service.IFlwDefinitionService.class));
        context.register(TxConfig.class, WorkflowServiceImpl.class);
        context.refresh();
        manager = context.getBean(RecordingTransactionManager.class);
        service = context.getBean(WorkflowService.class);

        RemoteStartProcessReturn started = new RemoteStartProcessReturn();
        started.setProcessInstanceId(100L);
        started.setTaskId(9L);
        when(taskService.startWorkFlow(any())).thenAnswer(inv -> {
            seen.add("start@" + state());
            return started;
        });
        doAnswer(inv -> {
            seen.add("complete@" + state());
            return null;
        }).when(taskService).completeTask(any());
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    private String state() {
        return TransactionSynchronizationManager.isActualTransactionActive() ? "tx" + manager.begins : "none";
    }

    private static RemoteStartProcess request() {
        RemoteStartProcess process = new RemoteStartProcess();
        process.setBusinessId("B1");
        process.setFlowCode("leave");
        return process;
    }

    @Test
    @DisplayName("启动与办理在同一个事务中执行，结束后提交")
    void oneTransaction() {
        service.startCompleteTask(request());

        assertThat(seen).containsExactly("start@tx1", "complete@tx1");
        assertThat(manager.begins).isEqualTo(1);
        assertThat(manager.commits).isEqualTo(1);
    }

    @Test
    @DisplayName("办理失败时整个事务回滚，异常原样抛出")
    void rollbackOnFailure() {
        doAnswer(inv -> {
            throw new ServiceException("流程任务不存在或任务已审批！");
        }).when(taskService).completeTask(any());

        assertThatThrownBy(() -> service.startCompleteTask(request()))
            .isInstanceOf(ServiceException.class).hasMessage("流程任务不存在或任务已审批！");
        assertThat(manager.rollbacks).isEqualTo(1);
        assertThat(manager.commits).isZero();
    }

    @Configuration
    @EnableTransactionManagement
    static class TxConfig {

        @Bean
        RecordingTransactionManager transactionManager() {
            return new RecordingTransactionManager();
        }
    }

    static class RecordingTransactionManager extends AbstractPlatformTransactionManager {

        int begins;
        int commits;
        int rollbacks;

        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {
            begins++;
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
            commits++;
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
            rollbacks++;
        }
    }

}
