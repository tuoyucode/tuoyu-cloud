package org.tuoyu.workflow.service;

import cn.hutool.core.lang.tree.Tree;
import org.tuoyu.workflow.domain.bo.FlowCategoryBo;
import org.tuoyu.workflow.domain.vo.FlowCategoryVo;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 流程分类 服务层
 *
 * @author tuoyu
 */
public interface IFlwCategoryService {

    /**
     * 查询流程分类详情（带上级分类名称）
     *
     * @param categoryId 分类 ID
     * @return 分类视图，不存在时为 null
     */
    FlowCategoryVo queryById(Long categoryId);

    /**
     * 查询分类名称（带缓存）
     *
     * @param categoryId 分类 ID
     * @return 分类名称，不存在或 ID 为 null 时为 null
     */
    String selectCategoryNameById(Long categoryId);

    /**
     * 批量查询分类名称
     *
     * @param categoryIds 分类 ID
     * @return ID 到名称的映射，入参为空时为空 Map
     */
    Map<Long, String> selectCategoryNameByIds(Set<Long> categoryIds);

    /**
     * 查询流程分类列表
     *
     * @param bo 查询条件
     * @return 分类列表
     */
    List<FlowCategoryVo> queryList(FlowCategoryBo bo);

    /**
     * 按列表条件统计分类总数（导出前检查行数）
     *
     * @param bo 查询条件
     * @return 总数
     */
    long countList(FlowCategoryBo bo);

    /**
     * 查询分类树（多根），供各页面按分类筛选
     *
     * @param category 查询条件
     * @return 分类树，没有分类时为空列表
     */
    List<Tree<String>> selectCategoryTreeList(FlowCategoryBo category);

    /**
     * 新增流程分类：同一上级下名称唯一
     *
     * @param bo 分类信息
     */
    void insertByBo(FlowCategoryBo bo);

    /**
     * 修改流程分类：不能把上级改为自己或自己的下级，换上级时同步全部下级的祖级
     *
     * @param bo 分类信息
     */
    void updateByBo(FlowCategoryBo bo);

    /**
     * 删除流程分类：默认分类、有下级分类或已被流程定义使用的分类不能删除
     *
     * @param categoryId 分类 ID
     */
    void deleteWithValidById(Long categoryId);

}
