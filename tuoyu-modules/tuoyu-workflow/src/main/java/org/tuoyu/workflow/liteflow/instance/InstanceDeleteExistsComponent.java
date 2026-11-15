package org.tuoyu.workflow.liteflow.instance;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeBooleanComponent;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.domain.context.InstanceDeleteContext;

/**
 * 删除流程实例链路的条件节点：加载到实例时才校验权限、发布事件并执行删除
 *
 * @author tuoyu
 */
@LiteflowComponent("instanceDeleteExists")
@ConditionalOnEnable
public class InstanceDeleteExistsComponent extends NodeBooleanComponent {

    @Override
    public boolean processBoolean() {
        InstanceDeleteContext context = getContextBean(InstanceDeleteContext.class);
        return context.getFlowInstances() != null && !context.getFlowInstances().isEmpty();
    }

}
