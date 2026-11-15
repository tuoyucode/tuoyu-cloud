package org.tuoyu.workflow.liteflow.instance;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.warm.flow.core.FlowEngine;
import org.dromara.warm.flow.core.service.InsService;
import org.dromara.warm.flow.orm.entity.FlowHisTask;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.dromara.warm.flow.orm.mapper.FlowHisTaskMapper;
import org.dromara.warm.flow.orm.mapper.FlowTaskMapper;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.enums.TaskStatusEnum;
import org.tuoyu.workflow.domain.context.InstanceDeleteContext;
import org.tuoyu.workflow.mapper.FlwInstanceBizExtMapper;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 删除流程实例链路的执行节点：删除抄送人关联与业务扩展信息后，运行中的实例交由流程引擎删除
 * （连同任务、历史任务与办理人）；已结束的实例依次删除任务、历史任务、实例与任务的办理人
 *
 * @author tuoyu
 */
@Slf4j
@RequiredArgsConstructor
@LiteflowComponent("instanceDeleteExecute")
@ConditionalOnEnable
public class InstanceDeleteExecuteComponent extends NodeComponent {

    private final InsService insService;

    private final FlowHisTaskMapper flowHisTaskMapper;

    private final FlowTaskMapper flowTaskMapper;

    private final FlwInstanceBizExtMapper flwInstanceBizExtMapper;

    @Override
    public void process() {
        InstanceDeleteContext context = getContextBean(InstanceDeleteContext.class);
        List<Long> instanceIds = context.getDeleteInstanceIds();
        if (instanceIds == null || instanceIds.isEmpty()) {
            return;
        }
        deleteCopyUsers(instanceIds);
        flwInstanceBizExtMapper.deleteByInstIds(instanceIds);
        if (context.isHistory()) {
            deleteFinished(context, instanceIds);
        } else {
            context.setResult(insService.remove(instanceIds));
        }
    }

    /**
     * 抄送关联挂在历史任务上，引擎删除历史任务后就没有入口清理它，先按任务 ID 删除抄送人
     */
    private void deleteCopyUsers(List<Long> instanceIds) {
        List<FlowHisTask> copyTasks = flowHisTaskMapper.selectList(Wrappers.lambdaQuery(FlowHisTask.class)
            .select(FlowHisTask::getTaskId)
            .in(FlowHisTask::getInstanceId, instanceIds)
            .eq(FlowHisTask::getFlowStatus, TaskStatusEnum.COPY.getStatus()));
        Set<Long> copyTaskIds = copyTasks == null ? Set.of() : copyTasks.stream()
            .map(FlowHisTask::getTaskId)
            .filter(Objects::nonNull)
            .collect(Collectors.toCollection(LinkedHashSet::new));
        if (!copyTaskIds.isEmpty()) {
            FlowEngine.userService().deleteByTaskIds(List.copyOf(copyTaskIds));
        }
    }

    /**
     * 已结束的实例：删除任务与任务的办理人、历史任务，最后删除实例本身
     */
    private void deleteFinished(InstanceDeleteContext context, List<Long> instanceIds) {
        List<FlowTask> tasks = flowTaskMapper.selectList(Wrappers.lambdaQuery(FlowTask.class)
            .select(FlowTask::getId)
            .in(FlowTask::getInstanceId, instanceIds));
        List<Long> taskIds = tasks == null ? List.of() : tasks.stream()
            .map(FlowTask::getId)
            .filter(Objects::nonNull)
            .toList();
        if (!taskIds.isEmpty()) {
            FlowEngine.userService().deleteByTaskIds(taskIds);
        }
        FlowEngine.taskService().deleteByInsIds(instanceIds);
        FlowEngine.hisTaskService().deleteByInsIds(instanceIds);
        FlowEngine.insService().removeByIds(instanceIds);
        context.setResult(true);
    }

}
