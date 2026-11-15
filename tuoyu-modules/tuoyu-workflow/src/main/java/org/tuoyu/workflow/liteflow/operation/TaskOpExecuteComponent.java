package org.tuoyu.workflow.liteflow.operation;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;
import org.dromara.warm.flow.core.service.TaskService;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.domain.context.TaskOperationContext;

/**
 * 任务操作执行：按操作类型设置历史状态并调用流程引擎（委派 depute、转办 transfer、
 * 加签 sign、减签 sign_off）；ignore 为 false 时引擎校验当前用户是该任务的办理人
 *
 * @author tuoyu
 */
@RequiredArgsConstructor
@LiteflowComponent("taskOpExecute")
@ConditionalOnEnable
public class TaskOpExecuteComponent extends NodeComponent {

    private final TaskService taskService;

    @Override
    public void process() {
        TaskOperationContext context = getContextBean(TaskOperationContext.class);
        Long taskId = context.getTaskOperationBo().getTaskId();
        boolean result = switch (context.getOperation()) {
            case DELEGATE_TASK -> taskService.depute(taskId, context.getFlowParams().hisStatus("depute"));
            case TRANSFER_TASK -> taskService.transfer(taskId, context.getFlowParams().hisStatus("transfer"));
            case ADD_SIGNATURE -> taskService.addSignature(taskId, context.getFlowParams().hisStatus("sign"));
            case REDUCTION_SIGNATURE -> taskService.reductionSignature(taskId,
                context.getFlowParams().hisStatus("sign_off"));
        };
        context.setResult(result);
    }

}
