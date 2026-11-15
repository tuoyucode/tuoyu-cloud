package org.tuoyu.workflow.service.impl;

import org.dromara.warm.flow.core.dto.DefJson;
import org.dromara.warm.flow.core.dto.NodeJson;
import org.dromara.warm.flow.core.dto.PromptContent;
import org.dromara.warm.flow.orm.entity.FlowHisTask;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.dromara.warm.flow.orm.mapper.FlowHisTaskMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.tuoyu.common.core.service.DictService;
import org.tuoyu.system.api.RemoteDeptService;
import org.tuoyu.system.api.RemoteUserService;
import org.tuoyu.system.api.domain.vo.RemoteUserVo;
import org.tuoyu.workflow.support.Tables;
import org.tuoyu.workflow.support.WorkflowTestContext;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 流程图的悬浮提示。被测类由 Spring 创建（开关 {@code warm-flow.node-tooltip} 由容器注入）。
 */
@DisplayName("流程图提示信息")
class FlwChartExtServiceContractTest {

    private WorkflowTestContext ctx;
    private FlowHisTaskMapper hisTaskMapper;
    private DictService dictService;
    private RemoteUserService userService;
    private RemoteDeptService deptService;

    @BeforeAll
    static void tables() {
        Tables.register();
    }

    @BeforeEach
    void setUp() {
        ctx = WorkflowTestContext.open().loginAs(7L);
        hisTaskMapper = mock(FlowHisTaskMapper.class);
        dictService = mock(DictService.class);
        userService = mock(RemoteUserService.class);
        deptService = mock(RemoteDeptService.class);
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    private FlwChartExtServiceImpl create(boolean tooltip) {
        AnnotationConfigApplicationContext spring = new AnnotationConfigApplicationContext();
        spring.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test",
            Map.of("warm-flow.enabled", "true", "warm-flow.node-tooltip", String.valueOf(tooltip))));
        spring.getBeanFactory().registerSingleton("hisTaskMapper", hisTaskMapper);
        spring.getBeanFactory().registerSingleton("dictService", dictService);
        spring.getBeanFactory().registerSingleton("userService", userService);
        spring.getBeanFactory().registerSingleton("deptService", deptService);
        spring.register(FlwChartExtServiceImpl.class);
        spring.refresh();
        return spring.getBean(FlwChartExtServiceImpl.class);
    }

    private static DefJson defJson() {
        FlowInstance instance = new FlowInstance();
        instance.setId(100L);
        List<NodeJson> nodes = new ArrayList<>();
        nodes.add(new NodeJson().setNodeCode("a").setNodeName("部门审批"));
        nodes.add(new NodeJson().setNodeCode("b").setNodeName("总经理审批"));
        return new DefJson().setFlowName("请假").setInstance(instance).setNodeList(nodes);
    }

    private static FlowHisTask his(String nodeCode, String approver, String status, Date create, Date update) {
        FlowHisTask his = new FlowHisTask();
        his.setNodeCode(nodeCode);
        his.setApprover(approver);
        his.setFlowStatus(status);
        his.setCreateTime(create);
        his.setUpdateTime(update);
        return his;
    }

    @Test
    @DisplayName("关闭提示时不设置提示内容、不查询历史任务")
    void disabled() {
        FlwChartExtServiceImpl service = create(false);
        DefJson defJson = defJson();
        service.initPromptContent(defJson);
        service.execute(defJson);
        assertThat(defJson.getTopText()).isNull();
        assertThat(defJson.getNodeList().getFirst().getPromptContent()).isNull();
        verifyNoInteractions(hisTaskMapper, userService, deptService, dictService);
    }

    @Test
    @DisplayName("初始化：顶部显示流程名称，每个节点第一行为任务名称")
    void init() {
        FlwChartExtServiceImpl service = create(true);
        DefJson defJson = defJson();
        service.initPromptContent(defJson);
        assertThat(defJson.getTopText()).isEqualTo("流程名称: 请假");
        PromptContent.InfoItem first = defJson.getNodeList().get(1).getPromptContent().getInfo().getFirst();
        assertThat(first.getPrefix()).isEqualTo("任务名称: ");
        assertThat(first.getContent()).isEqualTo("总经理审批");
    }

    @Test
    @DisplayName("按节点追加审批人：每个审批人只取最近一次办理，列出账号、审批状态、耗时与办理时间")
    void execute() {
        FlwChartExtServiceImpl service = create(true);
        Date t0 = new Date(1_700_000_000_000L);
        Date t1 = new Date(t0.getTime() + 61_000L);
        Date t2 = new Date(t0.getTime() + 3_661_000L);
        when(hisTaskMapper.selectList(any())).thenReturn(List.of(
            his("a", "5", "pass", t0, t2),
            his("a", "5", "back", t0, t1)));
        RemoteUserVo user = new RemoteUserVo();
        user.setUserId(5L);
        user.setDeptId(20L);
        user.setUserName("zhangsan");
        user.setNickName("张三");
        when(userService.selectListByIds(anyCollection())).thenReturn(List.of(user));
        when(deptService.selectDeptNamesByIds(anyCollection())).thenReturn(Map.of(20L, "研发部"));
        when(dictService.getAllDictByDictType("wf_task_status")).thenReturn(Map.of("pass", "通过", "back", "退回"));

        DefJson defJson = defJson();
        service.initPromptContent(defJson);
        service.execute(defJson);

        List<PromptContent.InfoItem> info = defJson.getNodeList().getFirst().getPromptContent().getInfo();
        assertThat(info).extracting(PromptContent.InfoItem::getPrefix)
            .containsExactly("任务名称: ", "👥 张三（研发部）", "用户账号: ", "审批状态: ", "审批耗时: ", "办理时间: ");
        assertThat(info.get(2).getContent()).isEqualTo("zhangsan");
        assertThat(info.get(3).getContent()).isEqualTo("通过");
        assertThat(info.get(4).getContent()).isEqualTo("1小时1分1秒");
        assertThat(defJson.getNodeList().get(1).getPromptContent().getInfo()).hasSize(1);
    }

}
