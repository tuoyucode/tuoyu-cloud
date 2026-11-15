package org.tuoyu.workflow.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.yulichang.base.MPJBaseMapper;
import org.dromara.warm.flow.core.enums.NodeType;
import org.dromara.warm.flow.orm.entity.FlowDefinition;
import org.dromara.warm.flow.orm.entity.FlowHisTask;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.tuoyu.common.core.utils.StringUtils;
import org.tuoyu.common.mybatis.core.query.LambdaJoinQueryBuilder;
import org.tuoyu.common.mybatis.core.query.QueryBuilder;
import org.tuoyu.workflow.common.enums.TaskStatusEnum;
import org.tuoyu.workflow.domain.FlowInstanceBizExt;
import org.tuoyu.workflow.domain.bo.FlowTaskBo;
import org.tuoyu.workflow.domain.vo.FlowHisTaskVo;

import java.util.List;

/**
 * 历史任务 Mapper：已办任务的联表分页
 *
 * @author tuoyu
 */
public interface FlwHisTaskMapper extends MPJBaseMapper<FlowHisTask> {

    /**
     * 已办任务分页：办理产生的历史记录（中间节点与串行、并行网关），抄送记录不算已办；
     * 表单路径优先取历史任务自身的，为空白时取流程定义的
     *
     * @param page        分页参数
     * @param bo          查询条件
     * @param categoryIds 分类 ID（含下级），按分类筛选时传入
     * @param userId      办理人用户 ID，查某个用户的已办时传入；为空白时查全部已办
     * @return 填充了结果与总数的分页对象
     */
    default Page<FlowHisTaskVo> getListFinishTask(Page<FlowHisTaskVo> page, FlowTaskBo bo, List<String> categoryIds,
                                                  String userId) {
        LambdaJoinQueryBuilder<FlowHisTask> query = QueryBuilder.lambdaJoin("a", FlowHisTask.class)
            .select("a", FlowHisTask::getId, FlowHisTask::getNodeCode, FlowHisTask::getNodeName,
                FlowHisTask::getCooperateType, FlowHisTask::getApprover, FlowHisTask::getCollaborator,
                FlowHisTask::getNodeType, FlowHisTask::getTargetNodeCode, FlowHisTask::getTargetNodeName,
                FlowHisTask::getDefinitionId, FlowHisTask::getInstanceId)
            .selectAs("a", FlowHisTask::getFlowStatus, FlowHisTaskVo::getFlowTaskStatus)
            .select("a", FlowHisTask::getMessage, FlowHisTask::getExt, FlowHisTask::getCreateTime,
                FlowHisTask::getUpdateTime, FlowHisTask::getFormCustom)
            .selectAs("COALESCE(NULLIF(TRIM(a.form_path), ''), NULLIF(TRIM(c.form_path), ''))", FlowHisTaskVo::getFormPath)
            .select("b", FlowInstance::getFlowStatus, FlowInstance::getBusinessId, FlowInstance::getCreateBy)
            .select("c", FlowDefinition::getFlowName, FlowDefinition::getFlowCode, FlowDefinition::getCategory,
                FlowDefinition::getVersion)
            .select("biz", FlowInstanceBizExt::getBusinessCode, FlowInstanceBizExt::getBusinessTitle)
            .leftJoin(FlowInstance.class, "b", FlowInstance::getId, FlowHisTask::getInstanceId)
            .leftJoin(FlowDefinition.class, "c", FlowDefinition::getId, FlowHisTask::getDefinitionId)
            .leftJoin(FlowInstanceBizExt.class, "biz", FlowInstanceBizExt::getInstanceId, FlowInstance::getId)
            .in("a", FlowHisTask::getNodeType,
                List.of(NodeType.BETWEEN.getKey(), NodeType.SERIAL.getKey(), NodeType.PARALLEL.getKey()))
            .ne("a", FlowHisTask::getFlowStatus, TaskStatusEnum.COPY.getStatus())
            .likeIfText("a", FlowHisTask::getNodeName, bo.getNodeName())
            .likeIfText("c", FlowDefinition::getFlowName, bo.getFlowName())
            .likeIfText("c", FlowDefinition::getFlowCode, bo.getFlowCode())
            .likeIfText("b", FlowInstance::getFlowStatus, bo.getFlowStatus())
            .inIfNotEmpty("b", FlowInstance::getCreateBy, bo.getCreateByIds())
            .inIfNotEmpty("c", FlowDefinition::getCategory, categoryIds)
            .betweenParams("a", FlowHisTask::getCreateTime, bo.getParams(), "beginTime", "endTime");
        if (StringUtils.isNotBlank(userId)) {
            query.eq("a", FlowHisTask::getNodeType, NodeType.BETWEEN.getKey())
                .eq("a", FlowHisTask::getApprover, userId);
        }
        return query.orderByDesc("a", FlowHisTask::getCreateTime)
            .orderByDesc("a", FlowHisTask::getUpdateTime)
            .page(page, FlowHisTaskVo.class);
    }

}
