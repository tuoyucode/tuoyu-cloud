package org.tuoyu.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.tuoyu.common.mybatis.core.query.QueryBuilder;
import org.tuoyu.workflow.domain.FlowCategory;
import org.tuoyu.workflow.domain.vo.FlowCategoryVo;

import java.util.ArrayList;
import java.util.List;

/**
 * 流程分类 Mapper
 *
 * @author tuoyu
 */
public interface FlwCategoryMapper extends BaseMapper<FlowCategory> {

    /**
     * 某个分类及其全部下级分类的 ID：按分类查询流程定义时要把子分类一并纳入
     *
     * @param parentId 分类 ID
     * @return 祖级中含 parentId 的全部分类 ID，末尾为 parentId 本身（可修改的列表）
     */
    default List<Long> selectCategoryIdsByParentId(Long parentId) {
        List<Long> categoryIds = new ArrayList<>(
            selectList(QueryBuilder.lambda(FlowCategory.class)
                    .select(FlowCategory::getCategoryId)
                    .findInSet(parentId, "ancestors")
                    .build())
                .stream().map(FlowCategory::getCategoryId).toList());
        categoryIds.add(parentId);
        return categoryIds;
    }

    /**
     * 本接口不再声明其他方法：列表与统计直接使用 {@code selectList} / {@code selectPage}，
     * 视图转换由服务层完成（{@link FlowCategoryVo}）
     */

}
