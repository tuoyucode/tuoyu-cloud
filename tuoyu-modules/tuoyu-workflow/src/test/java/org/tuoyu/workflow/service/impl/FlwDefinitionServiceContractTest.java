package org.tuoyu.workflow.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.dromara.warm.flow.core.dto.DefJson;
import org.dromara.warm.flow.core.enums.PublishStatus;
import org.dromara.warm.flow.orm.entity.FlowDefinition;
import org.dromara.warm.flow.orm.entity.FlowHisTask;
import org.dromara.warm.flow.orm.entity.FlowNode;
import org.dromara.warm.flow.orm.mapper.FlowDefinitionMapper;
import org.dromara.warm.flow.orm.mapper.FlowHisTaskMapper;
import org.dromara.warm.flow.orm.mapper.FlowNodeMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.tuoyu.common.core.domain.PageResult;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.mybatis.core.page.PageParam;
import org.tuoyu.workflow.domain.vo.FlowDefinitionVo;
import org.tuoyu.workflow.mapper.FlwCategoryMapper;
import org.tuoyu.workflow.service.IFlwCommonService;
import org.tuoyu.workflow.support.ServiceFactory;
import org.tuoyu.workflow.support.Tables;
import org.tuoyu.workflow.support.WorkflowTestContext;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("流程定义服务")
class FlwDefinitionServiceContractTest {

    private WorkflowTestContext ctx;
    private FlowDefinitionMapper definitionMapper;
    private FlowHisTaskMapper hisTaskMapper;
    private FlowNodeMapper nodeMapper;
    private FlwCategoryMapper categoryMapper;
    private IFlwCommonService commonService;
    private FlwDefinitionServiceImpl service;

    @BeforeAll
    static void tables() {
        Tables.register();
    }

    @BeforeEach
    void setUp() {
        ctx = WorkflowTestContext.open().loginAs(7L);
        definitionMapper = mock(FlowDefinitionMapper.class);
        hisTaskMapper = mock(FlowHisTaskMapper.class);
        nodeMapper = mock(FlowNodeMapper.class);
        categoryMapper = mock(FlwCategoryMapper.class);
        commonService = mock(IFlwCommonService.class);
        service = ServiceFactory.create(FlwDefinitionServiceImpl.class, ctx.defService, definitionMapper, hisTaskMapper,
            nodeMapper, categoryMapper, commonService);
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    private static FlowNode node(String code, String name, int type, String permissionFlag) {
        FlowNode node = new FlowNode();
        node.setNodeCode(code);
        node.setNodeName(name);
        node.setNodeType(type);
        node.setPermissionFlag(permissionFlag);
        return node;
    }

    @Test
    @DisplayName("激活、挂起：没有更新时说明是哪种操作失败")
    void active() {
        when(ctx.defService.active(1L)).thenReturn(true);
        when(ctx.defService.unActive(1L)).thenReturn(false);
        assertThatCode(() -> service.active(1L, true)).doesNotThrowAnyException();
        assertThatThrownBy(() -> service.active(1L, false))
            .isInstanceOf(ServiceException.class).hasMessage("挂起流程定义失败，流程定义未更新");
        when(ctx.defService.active(2L)).thenReturn(false);
        assertThatThrownBy(() -> service.active(2L, true))
            .isInstanceOf(ServiceException.class).hasMessage("激活流程定义失败，流程定义未更新");
    }

    @Test
    @DisplayName("新增、修改、取消发布、复制：流程引擎返回失败时拒绝")
    void engineFailures() {
        assertThatThrownBy(() -> service.insertDefinition(new FlowDefinition()))
            .isInstanceOf(ServiceException.class).hasMessage("新增流程定义失败");
        assertThatThrownBy(() -> service.updateDefinition(new FlowDefinition()))
            .isInstanceOf(ServiceException.class).hasMessage("流程定义不存在，无法修改");
        assertThatThrownBy(() -> service.unPublish(1L))
            .isInstanceOf(ServiceException.class).hasMessage("取消发布流程定义失败，流程定义未更新");
        assertThatThrownBy(() -> service.copyDef(1L))
            .isInstanceOf(ServiceException.class).hasMessage("复制流程定义失败");

        when(ctx.defService.checkAndSave(any())).thenReturn(true);
        when(ctx.defService.updateById(any())).thenReturn(true);
        when(ctx.defService.unPublish(1L)).thenReturn(true);
        when(ctx.defService.copyDef(1L)).thenReturn(true);
        assertThatCode(() -> {
            service.insertDefinition(new FlowDefinition());
            service.updateDefinition(new FlowDefinition());
            service.unPublish(1L);
            service.copyDef(1L);
        }).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("发布：申请人节点以外的中间节点都要配置办理人，否则列出这些节点并拒绝")
    void publishRequiresHandlers() {
        when(commonService.applyNodeCode(1L)).thenReturn("apply");
        when(nodeMapper.selectList(any())).thenReturn(List.of(
            node("start", "开始", 0, null),
            node("apply", "申请人", 1, null),
            node("a", "部门审批", 1, ""),
            node("b", "总经理审批", 1, null),
            node("c", "财务审批", 1, "role:1"),
            node("end", "结束", 2, null)));

        assertThatThrownBy(() -> service.publish(1L))
            .isInstanceOf(ServiceException.class).hasMessage("节点【部门审批,总经理审批】未配置办理人!");
        verify(ctx.defService, never()).publish(anyLong());
    }

    @Test
    @DisplayName("发布：校验通过后由流程引擎发布，引擎没有更新时拒绝")
    void publish() {
        when(commonService.applyNodeCode(1L)).thenReturn("apply");
        when(nodeMapper.selectList(any())).thenReturn(List.of(node("apply", "申请人", 1, null), node("c", "财务审批", 1, "role:1")));
        assertThatThrownBy(() -> service.publish(1L))
            .isInstanceOf(ServiceException.class).hasMessage("发布流程定义失败，流程定义未更新");
        when(ctx.defService.publish(1L)).thenReturn(true);
        assertThatCode(() -> service.publish(1L)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("删除：已有历史任务（被流程实例使用过）的定义不能删除，提示中列出流程编码")
    void removeInUse() {
        FlowHisTask his = new FlowHisTask();
        his.setDefinitionId(1L);
        when(hisTaskMapper.selectList(any())).thenReturn(List.of(his));
        FlowDefinition definition = new FlowDefinition();
        definition.setId(1L);
        definition.setFlowCode("leave");
        when(definitionMapper.selectByIds(any())).thenReturn(List.of(definition));

        assertThatThrownBy(() -> service.removeDef(List.of(1L, 2L)))
            .isInstanceOf(ServiceException.class).hasMessage("流程定义【leave】已被使用不可被删除！");
        verify(ctx.defService, never()).removeDef(any());
    }

    @Test
    @DisplayName("删除：没有被使用时由流程引擎删除")
    void remove() {
        when(hisTaskMapper.selectList(any())).thenReturn(List.of());
        service.removeDef(List.of(1L, 2L));
        verify(ctx.defService).removeDef(List.of(1L, 2L));
    }

    @Test
    @DisplayName("列表：按分类查询时包含全部下级分类；结果转为视图对象")
    void queryList() {
        when(categoryMapper.selectCategoryIdsByParentId(10L)).thenReturn(List.of(11L, 10L));
        FlowDefinition definition = new FlowDefinition();
        definition.setId(1L);
        definition.setFlowCode("leave");
        definition.setFlowName("请假");
        definition.setCategory("11");
        definition.setIsPublish(PublishStatus.PUBLISHED.getKey());
        Page<FlowDefinition> page = new Page<>(1, 10);
        page.setRecords(List.of(definition));
        page.setTotal(1);
        when(definitionMapper.selectPage(any(), any())).thenReturn(page);

        FlowDefinition query = new FlowDefinition();
        query.setCategory("10");
        PageResult<FlowDefinitionVo> result = service.queryList(query, new PageParam(1, 10));

        verify(categoryMapper).selectCategoryIdsByParentId(10L);
        assertThat(result.getTotal()).isEqualTo(1L);
        assertThat(result.getItems()).extracting(FlowDefinitionVo::getFlowCode).containsExactly("leave");
        assertThat(result.getItems().getFirst().getIsPublish()).isEqualTo(1);

        PageResult<FlowDefinitionVo> unpublished = service.unPublishList(new FlowDefinition(), new PageParam(1, 10));
        assertThat(unpublished.getItems()).hasSize(1);
    }

    @Test
    @DisplayName("导入：按文件内容导入到指定分类；导出：以附件返回流程定义的 JSON")
    void importAndExport() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "leave.json", "application/json",
            "{\"flowCode\":\"leave\",\"flowName\":\"请假\"}".getBytes(StandardCharsets.UTF_8));
        service.importJson(file, "11");
        ArgumentCaptor<DefJson> imported = ArgumentCaptor.forClass(DefJson.class);
        verify(ctx.defService).importDef(imported.capture());
        assertThat(imported.getValue().getFlowCode()).isEqualTo("leave");
        assertThat(imported.getValue().getCategory()).isEqualTo("11");

        when(ctx.defService.exportJson(1L)).thenReturn("{\"flowCode\":\"请假\"}");
        assertThat(service.exportJson(1L)).isEqualTo("{\"flowCode\":\"请假\"}");
        MockHttpServletResponse response = new MockHttpServletResponse();
        service.exportDef(1L, response);
        assertThat(response.getContentType()).startsWith("application/text");
        assertThat(response.getHeader("Content-Disposition")).isEqualTo("attachment;");
        byte[] expected = "{\"flowCode\":\"请假\"}".getBytes(StandardCharsets.UTF_8);
        assertThat(response.getContentAsByteArray()).isEqualTo(expected);
        assertThat(response.getHeader("Content-Length")).isEqualTo(String.valueOf(expected.length));
    }

}
