package org.tuoyu.workflow.liteflow.complete;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;
import org.dromara.warm.flow.core.FlowEngine;
import org.dromara.warm.flow.core.dto.FlowParams;
import org.dromara.warm.flow.core.entity.User;
import org.dromara.warm.flow.core.service.TaskService;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.dromara.warm.flow.orm.mapper.FlowTaskMapper;
import org.tuoyu.common.core.context.UserContext;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.constant.FlowConstant;
import org.tuoyu.workflow.domain.context.CompleteTaskContext;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 自动审批：当前用户仍是后续任务的办理人时按引擎自动意见继续办理，直到没有可自动办理的任务。
 * 每轮重新读取实例的任务（跳转后任务列表已变化），同一任务只办理一次，
 * 自动审批不继承人工办理时的抄送名单与通知
 *
 * @author tuoyu
 */
@RequiredArgsConstructor
@LiteflowComponent("completeAutoPass")
@ConditionalOnEnable
public class CompleteAutoPassComponent extends NodeComponent {

    private final TaskService taskService;
    private final FlowTaskMapper flowTaskMapper;

    @Override
    public void process() {
        CompleteTaskContext context = getContextBean(CompleteTaskContext.class);
        String userId = UserContext.userIdString();
        if (userId == null) {
            // 后台无用户身份的办理不自动审批
            return;
        }
        Long instanceId = context.getFlowTask().getInstanceId();
        Set<Long> handled = new HashSet<>();
        handled.add(context.getFlowTask().getId());
        while (true) {
            FlowTask target = nextAutoTask(instanceId, userId, handled);
            if (target == null) {
                return;
            }
            FlowParams params = context.getFlowParams();
            params.message("流程引擎自动审批！");
            params.variable(Map.of(FlowConstant.SUBMIT, false, FlowConstant.FLOW_COPY_LIST, List.of(),
                FlowConstant.MESSAGE_NOTICE, ""));
            taskService.skip(target.getId(), params);
            handled.add(target.getId());
        }
    }

    /**
     * 找出下一个可自动办理的任务：实例当前的任务中，本轮还没有办理过、且当前用户是其办理人的第一个任务
     */
    private FlowTask nextAutoTask(Long instanceId, String userId, Set<Long> handled) {
        List<FlowTask> tasks = flowTaskMapper.selectList(Wrappers.lambdaQuery(FlowTask.class)
            .eq(FlowTask::getInstanceId, instanceId));
        if (tasks == null) {
            return null;
        }
        for (FlowTask task : tasks) {
            if (task == null || task.getId() == null || handled.contains(task.getId())) {
                continue;
            }
            List<User> users = FlowEngine.userService().getByAssociateds(List.of(task.getId()));
            if (users == null) {
                continue;
            }
            boolean mine = users.stream()
                .filter(Objects::nonNull)
                .anyMatch(user -> userId.equals(user.getProcessedBy()));
            if (mine) {
                return task;
            }
        }
        return null;
    }

}
