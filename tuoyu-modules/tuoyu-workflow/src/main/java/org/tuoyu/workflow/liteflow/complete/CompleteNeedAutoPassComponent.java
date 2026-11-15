package org.tuoyu.workflow.liteflow.complete;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeBooleanComponent;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.domain.context.CompleteTaskContext;

/**
 * 办理的条件节点：流程实例开启自动审批时继续自动办理
 *
 * @author tuoyu
 */
@LiteflowComponent("completeNeedAutoPass")
@ConditionalOnEnable
public class CompleteNeedAutoPassComponent extends NodeBooleanComponent {

    @Override
    public boolean processBoolean() {
        CompleteTaskContext context = getContextBean(CompleteTaskContext.class);
        return Boolean.TRUE.equals(context.getAutoPass());
    }

}
