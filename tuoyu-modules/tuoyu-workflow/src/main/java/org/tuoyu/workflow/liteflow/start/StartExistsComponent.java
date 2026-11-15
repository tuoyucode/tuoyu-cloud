package org.tuoyu.workflow.liteflow.start;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeBooleanComponent;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.domain.context.StartProcessContext;

/**
 * 启动流程的条件节点：业务 ID 已有流程实例时走续提交分支
 *
 * @author tuoyu
 */
@LiteflowComponent("startExists")
@ConditionalOnEnable
public class StartExistsComponent extends NodeBooleanComponent {

    @Override
    public boolean processBoolean() {
        StartProcessContext context = getContextBean(StartProcessContext.class);
        return context.getExistingInstance() != null;
    }

}
