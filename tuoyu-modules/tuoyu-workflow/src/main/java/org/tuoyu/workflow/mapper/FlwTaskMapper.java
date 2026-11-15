package org.tuoyu.workflow.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.yulichang.base.MPJBaseMapper;
import org.dromara.warm.flow.core.enums.NodeType;
import org.dromara.warm.flow.orm.entity.FlowDefinition;
import org.dromara.warm.flow.orm.entity.FlowHisTask;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.dromara.warm.flow.orm.entity.FlowUser;
import org.tuoyu.common.core.utils.StringUtils;
import org.tuoyu.common.mybatis.core.query.LambdaJoinQueryBuilder;
import org.tuoyu.common.mybatis.core.query.QueryBuilder;
import org.tuoyu.workflow.common.enums.TaskAssigneeType;
import org.tuoyu.workflow.common.enums.TaskStatusEnum;
import org.tuoyu.workflow.domain.FlowInstanceBizExt;
import org.tuoyu.workflow.domain.bo.FlowTaskBo;
import org.tuoyu.workflow.domain.vo.FlowTaskVo;

import java.util.List;

/**
 * 流程任务 Mapper：待办与抄送的联表分页
 *
 * @author tuoyu
 */
public interface FlwTaskMapper extends MPJBaseMapper<FlowTask> {

    /**
     * 待办任务分页：中间节点的任务与办理人关联记录（flow_user）联表，同一任务有多个办理人时按 DISTINCT 去重；
     * 表单路径优先取任务自身的，为空白时取流程定义的
     *
     * @param page        分页参数
     * @param bo          查询条件
     * @param categoryIds 分类 ID（含下级），按分类筛选时传入
     * @param userId      办理人用户 ID，查某个用户的待办时传入；为空白时查全部待办
     * @return 填充了结果与总数的分页对象
     */
    default Page<FlowTaskVo> getListRunTask(Page<FlowTaskVo> page, FlowTaskBo bo, List<String> categoryIds, String userId) {
        LambdaJoinQueryBuilder<FlowTask> query = QueryBuilder.lambdaJoin("t", FlowTask.class)
            .distinct()
            .select("t", FlowTask::getId, FlowTask::getNodeCode, FlowTask::getNodeName, FlowTask::getNodeType,
                FlowTask::getDefinitionId, FlowTask::getInstanceId, FlowTask::getCreateTime, FlowTask::getUpdateTime)
            .select("uu", FlowUser::getProcessedBy, FlowUser::getType)
            .select("d", FlowDefinition::getFlowName, FlowDefinition::getFlowCode, FlowDefinition::getFormCustom,
                FlowDefinition::getCategory, FlowDefinition::getVersion)
            .select("i", FlowInstance::getBusinessId, FlowInstance::getFlowStatus, FlowInstance::getCreateBy)
            .select("biz", FlowInstanceBizExt::getBusinessCode, FlowInstanceBizExt::getBusinessTitle)
            .selectAs("COALESCE(NULLIF(TRIM(t.form_path), ''), NULLIF(TRIM(d.form_path), ''))", FlowTaskVo::getFormPath)
            .leftJoin(FlowUser.class, "uu", FlowUser::getAssociated, FlowTask::getId)
            .leftJoin(FlowDefinition.class, "d", FlowDefinition::getId, FlowTask::getDefinitionId)
            .leftJoin(FlowInstance.class, "i", FlowInstance::getId, FlowTask::getInstanceId)
            .leftJoin(FlowInstanceBizExt.class, "biz", FlowInstanceBizExt::getInstanceId, FlowInstance::getId)
            .eq("t", FlowTask::getNodeType, NodeType.BETWEEN.getKey())
            .in("uu", FlowUser::getType,
                List.of(TaskAssigneeType.APPROVER.getCode(), TaskAssigneeType.TRANSFER.getCode(),
                    TaskAssigneeType.DELEGATE.getCode()))
            .likeIfText("t", FlowTask::getNodeName, bo.getNodeName())
            .likeIfText("d", FlowDefinition::getFlowName, bo.getFlowName())
            .likeIfText("d", FlowDefinition::getFlowCode, bo.getFlowCode())
            .likeIfText("i", FlowInstance::getFlowStatus, bo.getFlowStatus())
            .inIfNotEmpty("i", FlowInstance::getCreateBy, bo.getCreateByIds())
            .inIfNotEmpty("d", FlowDefinition::getCategory, categoryIds)
            .betweenParams("t", FlowTask::getCreateTime, bo.getParams(), "beginTime", "endTime");
        if (StringUtils.isNotBlank(userId)) {
            query.eq("uu", FlowUser::getProcessedBy, userId)
                .eq("i", FlowInstance::getFlowStatus, TaskStatusEnum.WAITING.getStatus());
        }
        return query.orderByDesc("t", FlowTask::getCreateTime)
            .orderByDesc("t", FlowTask::getUpdateTime)
            .page(page, FlowTaskVo.class);
    }

    /**
     * 抄送任务分页：以抄送记录（flow_user 的 type=4）为主表关联历史任务；
     * 表单路径优先取历史任务自身的，为空白时取流程定义的
     *
     * @param page        分页参数
     * @param bo          查询条件
     * @param categoryIds 分类 ID（含下级），按分类筛选时传入
     * @param userId      抄送接收人用户 ID，查某个用户的抄送时传入；为空白时查全部
     * @return 填充了结果与总数的分页对象
     */
    default Page<FlowTaskVo> getTaskCopyByPage(Page<FlowTaskVo> page, FlowTaskBo bo, List<String> categoryIds, String userId) {
        LambdaJoinQueryBuilder<FlowUser> query = QueryBuilder.lambdaJoin("a", FlowUser.class)
            .select("a", FlowUser::getProcessedBy, FlowUser::getCreateTime)
            .select("b", FlowHisTask::getId, FlowHisTask::getUpdateTime, FlowHisTask::getFormCustom,
                FlowHisTask::getNodeName, FlowHisTask::getNodeCode)
            .selectAs("COALESCE(NULLIF(TRIM(b.form_path), ''), NULLIF(TRIM(d.form_path), ''))", FlowTaskVo::getFormPath)
            .select("c", FlowInstance::getBusinessId, FlowInstance::getFlowStatus, FlowInstance::getCreateBy)
            .select("d", FlowDefinition::getFlowName, FlowDefinition::getFlowCode, FlowDefinition::getCategory,
                FlowDefinition::getVersion)
            .select("biz", FlowInstanceBizExt::getBusinessCode, FlowInstanceBizExt::getBusinessTitle)
            .leftJoin(FlowHisTask.class, "b", FlowHisTask::getTaskId, FlowUser::getAssociated)
            .leftJoin(FlowInstance.class, "c", FlowInstance::getId, FlowHisTask::getInstanceId)
            .leftJoin(FlowDefinition.class, "d", FlowDefinition::getId, FlowInstance::getDefinitionId)
            .leftJoin(FlowInstanceBizExt.class, "biz", FlowInstanceBizExt::getInstanceId, FlowInstance::getId)
            .eq("a", FlowUser::getType, TaskAssigneeType.COPY.getCode())
            .likeIfText("b", FlowHisTask::getNodeName, bo.getNodeName())
            .likeIfText("d", FlowDefinition::getFlowName, bo.getFlowName())
            .likeIfText("d", FlowDefinition::getFlowCode, bo.getFlowCode())
            .likeIfText("c", FlowInstance::getFlowStatus, bo.getFlowStatus())
            .inIfNotEmpty("c", FlowInstance::getCreateBy, bo.getCreateByIds())
            .inIfNotEmpty("d", FlowDefinition::getCategory, categoryIds)
            .betweenParams("a", FlowUser::getCreateTime, bo.getParams(), "beginTime", "endTime");
        if (StringUtils.isNotBlank(userId)) {
            query.eq("a", FlowUser::getProcessedBy, userId);
        }
        return query.orderByDesc("a", FlowUser::getCreateTime)
            .orderByDesc("b", FlowHisTask::getUpdateTime)
            .page(page, FlowTaskVo.class);
    }

}
