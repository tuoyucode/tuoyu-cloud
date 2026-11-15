package org.tuoyu.workflow.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.yulichang.base.MPJBaseMapper;
import com.github.yulichang.wrapper.MPJLambdaWrapper;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.tuoyu.workflow.domain.vo.FlowInstanceVo;

/**
 * 流程实例 Mapper：联表分页的执行入口。查询条件由服务层构造（按状态区分运行中与已结束）
 *
 * @author tuoyu
 */
public interface FlwInstanceMapper extends MPJBaseMapper<FlowInstance> {

    /**
     * 联表分页查询流程实例（关联流程定义与业务扩展信息）
     *
     * @param page         分页参数
     * @param queryWrapper 查询条件
     * @return 填充了结果与总数的分页对象
     */
    default Page<FlowInstanceVo> selectInstanceList(Page<FlowInstanceVo> page, MPJLambdaWrapper<FlowInstance> queryWrapper) {
        return selectJoinPage(page, FlowInstanceVo.class, queryWrapper);
    }

}
