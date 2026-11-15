package org.tuoyu.workflow.service.impl;

import cn.hutool.core.lang.tree.Tree;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.dromara.warm.flow.orm.entity.FlowDefinition;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.workflow.common.constant.FlowConstant;
import org.tuoyu.workflow.domain.FlowCategory;
import org.tuoyu.workflow.domain.bo.FlowCategoryBo;
import org.tuoyu.workflow.domain.vo.FlowCategoryVo;
import org.tuoyu.workflow.mapper.FlwCategoryMapper;
import org.tuoyu.workflow.service.IFlwCategoryService;
import org.tuoyu.workflow.support.ServiceFactory;
import org.tuoyu.workflow.support.Tables;
import org.tuoyu.workflow.support.WorkflowTestContext;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("流程分类服务与分类名称翻译")
class FlwCategoryServiceContractTest {

    private WorkflowTestContext ctx;
    private FlwCategoryMapper mapper;
    private FlwCategoryServiceImpl service;

    @BeforeAll
    static void tables() {
        Tables.register();
    }

    @BeforeEach
    void setUp() {
        ctx = WorkflowTestContext.open(WorkflowTestContext.mysqlDataSource()).loginAs(7L);
        mapper = mock(FlwCategoryMapper.class);
        service = ServiceFactory.create(FlwCategoryServiceImpl.class, ctx.defService, mapper);
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    private static FlowCategoryBo bo(Long categoryId, Long parentId, String name) {
        FlowCategoryBo bo = new FlowCategoryBo();
        bo.setCategoryId(categoryId);
        bo.setParentId(parentId);
        bo.setCategoryName(name);
        return bo;
    }

    private static FlowCategory category(Long id, Long parentId, String ancestors, String name) {
        FlowCategory category = new FlowCategory();
        category.setCategoryId(id);
        category.setParentId(parentId);
        category.setAncestors(ancestors);
        category.setCategoryName(name);
        category.setOrderNum(id);
        return category;
    }

    @Test
    @DisplayName("删除：默认分类、有下级分类、已有流程定义时拒绝并说明原因")
    void deleteChecks() {
        assertThatThrownBy(() -> service.deleteWithValidById(FlowConstant.FLOW_CATEGORY_ID))
            .isInstanceOf(ServiceException.class).hasMessage("默认流程分类,不允许删除");

        when(mapper.exists(any())).thenReturn(true);
        assertThatThrownBy(() -> service.deleteWithValidById(10L))
            .isInstanceOf(ServiceException.class).hasMessage("存在下级流程分类,不允许删除");

        when(mapper.exists(any())).thenReturn(false);
        when(ctx.defService.exists(any())).thenReturn(true);
        assertThatThrownBy(() -> service.deleteWithValidById(10L))
            .isInstanceOf(ServiceException.class).hasMessage("流程分类存在流程定义,不允许删除");
        ArgumentCaptor<FlowDefinition> probe = ArgumentCaptor.forClass(FlowDefinition.class);
        verify(ctx.defService).exists(probe.capture());
        assertThat(probe.getValue().getCategory()).isEqualTo("10");
        verify(mapper, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("删除：没有下级分类与流程定义时按 ID 删除")
    void deleteEmptyCategory() {
        when(mapper.exists(any())).thenReturn(false);
        when(ctx.defService.exists(any())).thenReturn(false);
        service.deleteWithValidById(10L);
        verify(mapper).deleteById(10L);
    }

    @Test
    @DisplayName("新增、修改：同一父级下名称重复时拒绝")
    void duplicateName() {
        when(mapper.exists(any())).thenReturn(true);
        assertThatThrownBy(() -> service.insertByBo(bo(null, 1L, "请假")))
            .isInstanceOf(ServiceException.class).hasMessage("新增流程分类'请假'失败，流程分类名称已存在");
        assertThatThrownBy(() -> service.updateByBo(bo(10L, 1L, "请假")))
            .isInstanceOf(ServiceException.class).hasMessage("修改流程分类'请假'失败，流程分类名称已存在");
        verify(mapper, never()).insert(any(FlowCategory.class));
    }

    @Test
    @DisplayName("新增：父级不存在时拒绝；祖级为父级的祖级加父级 ID")
    void insert() {
        when(mapper.exists(any())).thenReturn(false);
        assertThatThrownBy(() -> service.insertByBo(bo(null, 99L, "请假")))
            .isInstanceOf(ServiceException.class).hasMessage("父级流程分类不存在!");

        when(mapper.selectById(1L)).thenReturn(category(1L, 0L, "0", "OA审批"));
        FlowCategoryBo bo = bo(null, 1L, "请假");
        bo.setOrderNum(3L);
        service.insertByBo(bo);
        ArgumentCaptor<FlowCategory> saved = ArgumentCaptor.forClass(FlowCategory.class);
        verify(mapper).insert(saved.capture());
        assertThat(saved.getValue().getAncestors()).isEqualTo("0,1");
        assertThat(saved.getValue().getParentId()).isEqualTo(1L);
        assertThat(saved.getValue().getCategoryName()).isEqualTo("请假");
        assertThat(saved.getValue().getOrderNum()).isEqualTo(3L);
    }

    @Test
    @DisplayName("修改：上级不能是自己；分类不存在、顶级分类改上级、新上级不存在时拒绝")
    void updateChecks() {
        when(mapper.exists(any())).thenReturn(false);
        assertThatThrownBy(() -> service.updateByBo(bo(10L, 10L, "请假")))
            .isInstanceOf(ServiceException.class).hasMessage("修改流程分类'请假'失败，上级流程分类不能是自己");

        assertThatThrownBy(() -> service.updateByBo(bo(10L, 1L, "请假")))
            .isInstanceOf(ServiceException.class).hasMessage("流程分类不存在，无法修改");

        when(mapper.selectById(1L)).thenReturn(category(1L, 0L, "0", "OA审批"));
        assertThatThrownBy(() -> service.updateByBo(bo(1L, 5L, "OA审批")))
            .isInstanceOf(ServiceException.class).hasMessage("不允许修改顶级分类的父级节点");

        when(mapper.selectById(10L)).thenReturn(category(10L, 1L, "0,1", "请假"));
        assertThatThrownBy(() -> service.updateByBo(bo(10L, 77L, "请假")))
            .isInstanceOf(ServiceException.class).hasMessage("父级流程分类不存在!");
        verify(mapper, never()).updateById(any(FlowCategory.class));
    }

    @Test
    @DisplayName("修改：上级不变时沿用原祖级")
    void updateKeepsAncestors() {
        when(mapper.exists(any())).thenReturn(false);
        when(mapper.selectById(10L)).thenReturn(category(10L, 1L, "0,1", "请假"));
        service.updateByBo(bo(10L, 1L, "请假单"));
        ArgumentCaptor<FlowCategory> saved = ArgumentCaptor.forClass(FlowCategory.class);
        verify(mapper).updateById(saved.capture());
        assertThat(saved.getValue().getAncestors()).isEqualTo("0,1");
        assertThat(saved.getValue().getCategoryName()).isEqualTo("请假单");
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("修改：换上级时更新自己与全部下级的祖级（只替换开头的旧祖级）")
    void updateMovesChildren() {
        when(mapper.exists(any())).thenReturn(false);
        when(mapper.selectById(10L)).thenReturn(category(10L, 1L, "0,1", "请假"));
        when(mapper.selectById(2L)).thenReturn(category(2L, 0L, "0", "人事"));
        when(mapper.selectList(any())).thenReturn(List.of(category(11L, 10L, "0,1,10", "年假"),
            category(12L, 11L, "0,1,10,11", "调休")));

        service.updateByBo(bo(10L, 2L, "请假"));

        ArgumentCaptor<FlowCategory> saved = ArgumentCaptor.forClass(FlowCategory.class);
        verify(mapper).updateById(saved.capture());
        assertThat(saved.getValue().getAncestors()).isEqualTo("0,2");
        ArgumentCaptor<Collection<FlowCategory>> children = ArgumentCaptor.forClass(Collection.class);
        verify(mapper).updateById(children.capture());
        assertThat(children.getValue()).extracting(FlowCategory::getCategoryId, FlowCategory::getAncestors)
            .containsExactly(org.assertj.core.groups.Tuple.tuple(11L, "0,2,10"), org.assertj.core.groups.Tuple.tuple(12L, "0,2,10,11"));
    }

    @Test
    @DisplayName("修改：上级不能是自己的下级（会形成环），不改动任何数据")
    void updateRejectsDescendantParent() {
        when(mapper.exists(any())).thenReturn(false);
        when(mapper.selectById(10L)).thenReturn(category(10L, 1L, "0,1", "请假"));
        when(mapper.selectById(11L)).thenReturn(category(11L, 10L, "0,1,10", "年假"));

        assertThatThrownBy(() -> service.updateByBo(bo(10L, 11L, "请假")))
            .isInstanceOf(ServiceException.class).hasMessage("修改流程分类'请假'失败，上级流程分类不能是自己的下级");
        verify(mapper, never()).updateById(any(FlowCategory.class));
        verify(mapper, never()).updateById(anyCollection());
    }

    @Test
    @DisplayName("详情：不存在时为 null；有上级时带上级名称")
    void queryById() {
        assertThat(service.queryById(10L)).isNull();
        when(mapper.selectById(10L)).thenReturn(category(10L, 1L, "0,1", "请假"));
        when(mapper.selectOne(any())).thenReturn(category(1L, 0L, "0", "OA审批"));
        FlowCategoryVo vo = service.queryById(10L);
        assertThat(vo.getCategoryId()).isEqualTo(10L);
        assertThat(vo.getCategoryName()).isEqualTo("请假");
        assertThat(vo.getParentName()).isEqualTo("OA审批");
    }

    @Test
    @DisplayName("名称：ID 为 null 时不查库；批量查询为空时返回空 Map")
    void names() {
        assertThat(service.selectCategoryNameById(null)).isNull();
        verify(mapper, never()).selectOne(any());
        when(mapper.selectOne(any())).thenReturn(category(10L, 1L, "0,1", "请假"));
        assertThat(service.selectCategoryNameById(10L)).isEqualTo("请假");

        assertThat(service.selectCategoryNameByIds(Set.of())).isEmpty();
        assertThat(service.selectCategoryNameByIds(null)).isEmpty();
        when(mapper.selectList(any())).thenReturn(List.of(category(10L, 1L, "0,1", "请假"), category(11L, 1L, "0,1", "出差")));
        assertThat(service.selectCategoryNameByIds(Set.of(10L, 11L))).containsExactlyInAnyOrderEntriesOf(Map.of(10L, "请假", 11L, "出差"));
    }

    @Test
    @DisplayName("统计：按列表条件统计总数")
    void countList() {
        Page<FlowCategory> page = new Page<>();
        page.setTotal(7);
        when(mapper.selectPage(any(), any())).thenReturn(page);
        assertThat(service.countList(new FlowCategoryBo())).isEqualTo(7L);
    }

    @Test
    @DisplayName("分类树：多根树，节点 ID 为字符串，名称在 label 下；没有分类时为空列表")
    void tree() {
        when(mapper.selectList(any())).thenReturn(List.of());
        assertThat(service.selectCategoryTreeList(new FlowCategoryBo())).isEmpty();

        when(mapper.selectList(any())).thenReturn(List.of(category(1L, 0L, "0", "OA审批"),
            category(10L, 1L, "0,1", "请假"), category(20L, 0L, "0", "财务")));
        List<Tree<String>> tree = service.selectCategoryTreeList(new FlowCategoryBo());
        assertThat(tree).extracting(Tree::getId).containsExactlyInAnyOrder("1", "20");
        Tree<String> oa = tree.stream().filter(t -> "1".equals(t.getId())).findFirst().orElseThrow();
        assertThat(oa.get("label")).isEqualTo("OA审批");
        assertThat(oa.getChildren()).extracting(Tree::getId).containsExactly("10");
        assertThat(oa.getChildren().getFirst().getParentId()).isEqualTo("1");
    }

    @Test
    @DisplayName("流程设计器的分类列表：ID、上级 ID 为字符串")
    void designerCategories() {
        when(mapper.selectList(any())).thenReturn(List.of(category(1L, 0L, "0", "OA审批"), category(10L, 1L, "0,1", "请假")));
        List<org.dromara.warm.flow.core.dto.Tree> list = service.queryCategory();
        assertThat(list).extracting(org.dromara.warm.flow.core.dto.Tree::getId).containsExactly("1", "10");
        assertThat(list).extracting(org.dromara.warm.flow.core.dto.Tree::getParentId).containsExactly("0", "1");
        assertThat(list).extracting(org.dromara.warm.flow.core.dto.Tree::getName).containsExactly("OA审批", "请假");
    }

    @Test
    @DisplayName("分类名称翻译：单个按 ID；批量时逗号分隔的多个 ID 用逗号连接名称，没有可识别的 ID 时为空 Map")
    void translation() {
        IFlwCategoryService categoryService = mock(IFlwCategoryService.class);
        CategoryNameTranslationImpl translation = ServiceFactory.create(CategoryNameTranslationImpl.class, categoryService);
        when(categoryService.selectCategoryNameById(10L)).thenReturn("请假");
        assertThat(translation.translation("10", null)).isEqualTo("请假");

        when(categoryService.selectCategoryNameByIds(any())).thenReturn(Map.of(10L, "请假", 11L, "出差"));
        Set<Object> keys = new LinkedHashSet<>(List.of("10,11", 10L));
        Map<Object, String> result = translation.translationBatch(keys, null);
        assertThat(result).containsEntry("10,11", "请假,出差").containsEntry(10L, "请假");

        assertThat(translation.translationBatch(new LinkedHashSet<>(List.of("")), null)).isEmpty();
    }

}
