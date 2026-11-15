package org.tuoyu.workflow.liteflow.operation;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeBooleanComponent;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.domain.context.TaskOperationContext;

/**
 * 任务操作的条件节点：操作生效且选择了消息类型时通知相关用户
 *
 * @author tuoyu
 */
@LiteflowComponent("taskOpNeedNotify")
@ConditionalOnEnable
public class TaskOpNeedNotifyComponent extends NodeBooleanComponent {

    @Override
    public boolean processBoolean() {
        TaskOperationContext context = getContextBean(TaskOperationContext.class);
        return context.isResult() && context.getTaskOperationBo().getMessageType() != null
            && !context.getTaskOperationBo().getMessageType().isEmpty();
    }

}
