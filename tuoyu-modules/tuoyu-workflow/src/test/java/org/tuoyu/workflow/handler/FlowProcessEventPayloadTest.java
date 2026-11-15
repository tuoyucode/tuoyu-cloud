package org.tuoyu.workflow.handler;

import cn.hutool.extra.spring.SpringUtil;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.tuoyu.workflow.api.event.ProcessDeleteEvent;
import org.tuoyu.workflow.api.event.ProcessEvent;
import org.tuoyu.workflow.api.event.ProcessTaskEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 流程事件的内容（业务模块按这些字段推进单据）。发布时机见 {@link FlowProcessEventHandlerTest}。
 */
@DisplayName("流程事件的内容")
class FlowProcessEventPayloadTest {

    private final List<ApplicationEvent> published = new ArrayList<>();
    private FlowProcessEventHandler handler;

    @BeforeEach
    void setUp() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getEnvironment().getPropertySources()
            .addFirst(new MapPropertySource("test", Map.of("spring.application.name", "tuoyu-workflow")));
        context.refresh();
        new SpringUtil().setApplicationContext(context);
        ApplicationEventPublisher publisher = event -> published.add((ApplicationEvent) event);
        handler = new FlowProcessEventHandler(publisher);
    }

    @AfterEach
    void tearDown() {
        new SpringUtil().setApplicationContext(null);
    }

    private static FlowInstance instance() {
        FlowInstance instance = new FlowInstance();
        instance.setId(100L);
        instance.setBusinessId("B1");
        instance.setNodeType(1);
        instance.setNodeCode("a");
        instance.setNodeName("部门审批");
        instance.setFlowStatus("waiting");
        return instance;
    }

    @Test
    @DisplayName("流程事件：流程编码、实例、业务 ID、实例当前节点、状态、参数与是否申请人提交")
    void processEvent() {
        Map<String, Object> params = Map.of("message", "同意");
        handler.processHandler("leave", instance(), "finish", params, false);

        ProcessEvent event = (ProcessEvent) published.getFirst();
        assertThat(event.getFlowCode()).isEqualTo("leave");
        assertThat(event.getInstanceId()).isEqualTo(100L);
        assertThat(event.getBusinessId()).isEqualTo("B1");
        assertThat(event.getNodeType()).isEqualTo(1);
        assertThat(event.getNodeCode()).isEqualTo("a");
        assertThat(event.getNodeName()).isEqualTo("部门审批");
        assertThat(event.getStatus()).isEqualTo("finish");
        assertThat(event.getParams()).isEqualTo(params);
        assertThat(event.getSubmit()).isFalse();
        assertThat(event.getOriginService()).isEqualTo("tuoyu-workflow");
    }

    @Test
    @DisplayName("任务事件：节点信息取新任务的，状态取实例的")
    void taskEvent() {
        FlowTask next = new FlowTask();
        next.setId(9L);
        next.setNodeType(1);
        next.setNodeCode("b");
        next.setNodeName("总经理审批");
        handler.processTaskHandler("leave", instance(), next, Map.of("message", "同意"));

        ProcessTaskEvent event = (ProcessTaskEvent) published.getFirst();
        assertThat(event.getFlowCode()).isEqualTo("leave");
        assertThat(event.getInstanceId()).isEqualTo(100L);
        assertThat(event.getBusinessId()).isEqualTo("B1");
        assertThat(event.getTaskId()).isEqualTo(9L);
        assertThat(event.getNodeType()).isEqualTo(1);
        assertThat(event.getNodeCode()).isEqualTo("b");
        assertThat(event.getNodeName()).isEqualTo("总经理审批");
        assertThat(event.getStatus()).isEqualTo("waiting");
        assertThat(event.getParams()).containsEntry("message", "同意");
    }

    @Test
    @DisplayName("删除事件：流程编码与业务 ID")
    void deleteEvent() {
        handler.processDeleteHandler("leave", "B1");
        ProcessDeleteEvent event = (ProcessDeleteEvent) published.getFirst();
        assertThat(event.getFlowCode()).isEqualTo("leave");
        assertThat(event.getBusinessId()).isEqualTo("B1");
    }

}
