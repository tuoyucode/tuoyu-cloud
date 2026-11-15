package org.tuoyu.workflow.liteflow.complete;

import cn.hutool.core.convert.Convert;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;
import org.dromara.warm.flow.core.dto.FlowParams;
import org.dromara.warm.flow.core.service.TaskService;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.constant.FlowConstant;
import org.tuoyu.workflow.domain.bo.CompleteTaskBo;
import org.tuoyu.workflow.domain.context.CompleteTaskContext;

import java.util.Map;

/**
 * 办理执行：按请求构建办理参数（通过、待审核、历史状态 pass）并跳转当前任务；
 * 是否忽略办理人、委派、会签校验只由流程变量决定（内部代码设置），读取实例的自动审批开关
 *
 * @author tuoyu
 */
@RequiredArgsConstructor
@LiteflowComponent("completeExecute")
@ConditionalOnEnable
public class CompleteExecuteComponent extends NodeComponent {

    private final TaskService taskService;

    @Override
    public void process() {
        CompleteTaskContext context = getContextBean(CompleteTaskContext.class);
        CompleteTaskBo request = context.getCompleteTaskBo();
        Map<String, Object> variables = request.getVariables();
        FlowParams params = FlowParams.build()
            .handler(request.getHandler())
            .variable(variables)
            .ignore(Convert.toBool(variables.get(FlowConstant.VAR_IGNORE), false))
            .ignoreDepute(Convert.toBool(variables.get(FlowConstant.VAR_IGNORE_DEPUTE), false))
            .ignoreCooperate(Convert.toBool(variables.get(FlowConstant.VAR_IGNORE_COOPERATE), false))
            .skipType("PASS")
            .message(request.getMessage())
            .flowStatus("waiting")
            .hisStatus("pass")
            .hisTaskExt(request.getFileId());
        context.setFlowParams(params);
        context.setAutoPass(Convert.toBool(context.getInstance().getVariableMap().get(FlowConstant.AUTO_PASS), false));
        taskService.skip(context.getFlowTask().getId(), params);
    }

}
