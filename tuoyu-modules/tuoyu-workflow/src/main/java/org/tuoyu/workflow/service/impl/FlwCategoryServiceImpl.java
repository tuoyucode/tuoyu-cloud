package org.tuoyu.workflow.service.impl;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.tree.Tree;
import lombok.RequiredArgsConstructor;
import org.dromara.warm.flow.core.service.DefService;
import org.dromara.warm.flow.orm.entity.FlowDefinition;
import org.dromara.warm.flow.ui.service.CategoryService;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.core.utils.BeanMapper;
import org.tuoyu.common.core.utils.TreeBuildUtils;
import org.tuoyu.common.mybatis.core.page.PageParam;
import org.tuoyu.common.mybatis.core.query.LambdaQueryBuilder;
import org.tuoyu.common.mybatis.core.query.QueryBuilder;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.constant.FlowConstant;
import org.tuoyu.workflow.domain.FlowCategory;
import org.tuoyu.workflow.domain.bo.FlowCategoryBo;
import org.tuoyu.workflow.domain.vo.FlowCategoryVo;
import org.tuoyu.workflow.mapper.FlwCategoryMapper;
import org.tuoyu.workflow.service.IFlwCategoryService;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 流程分类 服务层实现。分类是平台共享的数据（表不分租户），写接口只允许超级管理员
 *
 * @author tuoyu
 */
@ConditionalOnEnable
@RequiredArgsConstructor
@Service
public class FlwCategoryServiceImpl implements IFlwCategoryService, CategoryService {

    private final DefService defService;
    private final FlwCategoryMapper baseMapper;

    /**
     * 根分类的父 ID
     */
    private static final long ROOT_PARENT_ID = 0L;

    @Override
    public FlowCategoryVo queryById(Long categoryId) {
        FlowCategory category = baseMapper.selectById(categoryId);
        if (category == null) {
            return null;
        }
        FlowCategoryVo vo = BeanMapper.map(category, FlowCategoryVo.class);
        FlowCategory parent = baseMapper.selectOne(QueryBuilder.lambda(FlowCategory.class)
            .select(FlowCategory::getCategoryName)
            .eq(FlowCategory::getCategoryId, vo.getParentId())
            .build());
        vo.setParentName(parent == null ? null : parent.getCategoryName());
        return vo;
    }

    @Cacheable(cacheNames = FlowConstant.FLOW_CATEGORY_NAME, key = "#categoryId")
    @Override
    public String selectCategoryNameById(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        FlowCategory category = baseMapper.selectOne(QueryBuilder.lambda(FlowCategory.class)
            .select(FlowCategory::getCategoryName)
            .eq(FlowCategory::getCategoryId, categoryId)
            .build());
        return category == null ? null : category.getCategoryName();
    }

    @Override
    public Map<Long, String> selectCategoryNameByIds(Set<Long> categoryIds) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            return Map.of();
        }
        return baseMapper.selectList(QueryBuilder.lambda(FlowCategory.class)
                .select(FlowCategory::getCategoryId, FlowCategory::getCategoryName)
                .in(FlowCategory::getCategoryId, categoryIds)
                .build())
            .stream().collect(Collectors.toMap(FlowCategory::getCategoryId, FlowCategory::getCategoryName, (first, second) -> first));
    }

    @Override
    public List<FlowCategoryVo> queryList(FlowCategoryBo bo) {
        return BeanMapper.mapList(baseMapper.selectList(listQuery(bo).build()), FlowCategoryVo.class);
    }

    @Override
    public long countList(FlowCategoryBo bo) {
        return baseMapper.selectPage(PageParam.countOnly(), listQuery(bo).build()).getTotal();
    }

    @Override
    public List<Tree<String>> selectCategoryTreeList(FlowCategoryBo category) {
        List<FlowCategory> categories = baseMapper.selectList(listQuery(category).build());
        if (categories.isEmpty()) {
            return new ArrayList<>();
        }
        return TreeBuildUtils.buildMultiRoot(categories,
            item -> Convert.toStr(item.getCategoryId()),
            item -> Convert.toStr(item.getParentId()),
            (item, treeNode) -> {
                treeNode.setId(Convert.toStr(item.getCategoryId()));
                treeNode.setParentId(Convert.toStr(item.getParentId()));
                treeNode.setName(item.getCategoryName());
                treeNode.setWeight(item.getOrderNum());
            });
    }

    @Override
    public void insertByBo(FlowCategoryBo bo) {
        if (existsSameName(bo.getCategoryName(), bo.getParentId(), bo.getCategoryId())) {
            throw new ServiceException("新增流程分类'" + bo.getCategoryName() + "'失败，流程分类名称已存在");
        }
        FlowCategory parent = baseMapper.selectById(bo.getParentId());
        if (parent == null) {
            throw new ServiceException("父级流程分类不存在!");
        }
        FlowCategory entity = BeanMapper.map(bo, FlowCategory.class);
        entity.setAncestors(parent.getAncestors() + "," + bo.getParentId());
        baseMapper.insert(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = FlowConstant.FLOW_CATEGORY_NAME, key = "#bo.categoryId")
    @Override
    public void updateByBo(FlowCategoryBo bo) {
        if (existsSameName(bo.getCategoryName(), bo.getParentId(), bo.getCategoryId())) {
            throw new ServiceException("修改流程分类'" + bo.getCategoryName() + "'失败，流程分类名称已存在");
        }
        if (Objects.equals(bo.getParentId(), bo.getCategoryId())) {
            throw new ServiceException("修改流程分类'" + bo.getCategoryName() + "'失败，上级流程分类不能是自己");
        }
        FlowCategory original = baseMapper.selectById(bo.getCategoryId());
        if (original == null) {
            throw new ServiceException("流程分类不存在，无法修改");
        }
        if (Objects.equals(original.getParentId(), ROOT_PARENT_ID) && !Objects.equals(bo.getParentId(), ROOT_PARENT_ID)) {
            throw new ServiceException("不允许修改顶级分类的父级节点");
        }
        String ancestors = original.getAncestors();
        if (!Objects.equals(bo.getParentId(), original.getParentId())) {
            FlowCategory parent = baseMapper.selectById(bo.getParentId());
            if (parent == null) {
                throw new ServiceException("父级流程分类不存在!");
            }
            if (containsAncestor(parent.getAncestors(), bo.getCategoryId())) {
                throw new ServiceException("修改流程分类'" + bo.getCategoryName() + "'失败，上级流程分类不能是自己的下级");
            }
            ancestors = parent.getAncestors() + "," + parent.getCategoryId();
            moveChildren(bo.getCategoryId(), original.getAncestors(), ancestors);
        }
        FlowCategory entity = BeanMapper.map(bo, FlowCategory.class);
        entity.setAncestors(ancestors);
        baseMapper.updateById(entity);
    }

    @CacheEvict(cacheNames = FlowConstant.FLOW_CATEGORY_NAME, key = "#categoryId")
    @Override
    public void deleteWithValidById(Long categoryId) {
        if (Objects.equals(categoryId, FlowConstant.FLOW_CATEGORY_ID)) {
            throw new ServiceException("默认流程分类,不允许删除");
        }
        if (baseMapper.exists(QueryBuilder.lambda(FlowCategory.class).eq(FlowCategory::getParentId, categoryId).build())) {
            throw new ServiceException("存在下级流程分类,不允许删除");
        }
        FlowDefinition definition = new FlowDefinition();
        definition.setCategory(Convert.toStr(categoryId));
        if (defService.exists(definition)) {
            throw new ServiceException("流程分类存在流程定义,不允许删除");
        }
        baseMapper.deleteById(categoryId);
    }

    /**
     * 流程设计器的分类下拉：ID 与上级 ID 为字符串
     */
    @Override
    public List<org.dromara.warm.flow.core.dto.Tree> queryCategory() {
        return queryList(new FlowCategoryBo()).stream()
            .map(vo -> new org.dromara.warm.flow.core.dto.Tree(Convert.toStr(vo.getCategoryId()),
                vo.getCategoryName(), Convert.toStr(vo.getParentId()), null))
            .collect(Collectors.toList());
    }

    /**
     * 分类列表与统计共用的查询条件
     */
    private LambdaQueryBuilder<FlowCategory> listQuery(FlowCategoryBo bo) {
        return QueryBuilder.lambda(FlowCategory.class)
            .eqIfPresent(FlowCategory::getCategoryId, bo.getCategoryId())
            .eqIfPresent(FlowCategory::getParentId, bo.getParentId())
            .likeIfText(FlowCategory::getCategoryName, bo.getCategoryName())
            .orderByAsc(FlowCategory::getAncestors, FlowCategory::getParentId, FlowCategory::getOrderNum,
                FlowCategory::getCategoryId);
    }

    /**
     * 同一上级下是否已有同名分类
     */
    private boolean existsSameName(String categoryName, Long parentId, Long categoryId) {
        return baseMapper.exists(QueryBuilder.lambda(FlowCategory.class)
            .eq(FlowCategory::getCategoryName, categoryName)
            .eq(FlowCategory::getParentId, parentId)
            .ne(categoryId != null, FlowCategory::getCategoryId, categoryId)
            .build());
    }

    /**
     * 祖级列表中是否包含某个分类 ID（判断新上级是否为本分类的下级，避免形成环）
     */
    private static boolean containsAncestor(String ancestors, Long categoryId) {
        for (String ancestor : ancestors.split(",")) {
            if (Objects.equals(Convert.toLong(ancestor), categoryId)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 换上级后同步全部下级的祖级：只替换开头的旧祖级（第一次出现）
     */
    private void moveChildren(Long categoryId, String oldAncestors, String newAncestors) {
        List<FlowCategory> children = baseMapper.selectList(QueryBuilder.lambda(FlowCategory.class)
            .findInSet(categoryId, "ancestors")
            .build());
        if (children.isEmpty()) {
            return;
        }
        List<FlowCategory> changes = new ArrayList<>();
        for (FlowCategory child : children) {
            FlowCategory change = new FlowCategory();
            change.setCategoryId(child.getCategoryId());
            change.setAncestors(replaceLeadingAncestors(child.getAncestors(), oldAncestors, newAncestors));
            changes.add(change);
        }
        baseMapper.updateById(changes);
    }

    /**
     * 把祖级中第一次出现的旧祖级替换为新祖级
     */
    private static String replaceLeadingAncestors(String ancestors, String oldAncestors, String newAncestors) {
        int index = ancestors.indexOf(oldAncestors);
        if (index < 0) {
            return ancestors;
        }
        return ancestors.substring(0, index) + newAncestors + ancestors.substring(index + oldAncestors.length());
    }

}
