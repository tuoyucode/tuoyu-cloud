package org.tuoyu.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.tuoyu.common.mybatis.core.query.QueryBuilder;
import org.tuoyu.workflow.domain.FlowInstanceBizExt;

import java.util.Collection;
import java.util.List;

/**
 * 流程实例业务扩展信息 Mapper
 *
 * @author tuoyu
 */
public interface FlwInstanceBizExtMapper extends BaseMapper<FlowInstanceBizExt> {

    /**
     * 按流程实例保存业务扩展信息：同一实例只保留一条，重复启动（退回后再次提交）时覆盖
     *
     * @param entity 业务扩展信息
     * @return 影响行数
     */
    default int saveOrUpdateByInstanceId(FlowInstanceBizExt entity) {
        FlowInstanceBizExt existing = selectOne(QueryBuilder.lambda(FlowInstanceBizExt.class)
            .eq(FlowInstanceBizExt::getInstanceId, entity.getInstanceId())
            .build());
        if (existing != null) {
            entity.setId(existing.getId());
            return updateById(entity);
        }
        return insert(entity);
    }

    /**
     * 按流程实例删除业务扩展信息（逻辑删除）
     *
     * @param instanceIds 流程实例 ID
     * @return 影响行数
     */
    default int deleteByInstIds(Collection<Long> instanceIds) {
        if (instanceIds == null || instanceIds.isEmpty()) {
            return 0;
        }
        return delete(QueryBuilder.lambda(FlowInstanceBizExt.class)
            .in(FlowInstanceBizExt::getInstanceId, List.copyOf(instanceIds))
            .build());
    }

}
