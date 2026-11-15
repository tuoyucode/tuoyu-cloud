package org.tuoyu.workflow.liteflow.operation;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.extern.slf4j.Slf4j;
import org.dromara.warm.flow.core.dto.FlowParams;
import org.tuoyu.common.core.context.UserContext;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.core.utils.ValidatorUtils;
import org.tuoyu.common.core.validate.OnCreate;
import org.tuoyu.common.core.validate.OnUpdate;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.enums.TaskOperationEnum;
import org.tuoyu.workflow.domain.bo.TaskOperationBo;
import org.tuoyu.workflow.domain.context.TaskOperationContext;

import java.util.List;

/**
 * 任务操作准备：解析操作类型，按操作校验请求的必填项（委派、转办要 userId，加签、减签要 userIds），
 * 构建操作参数——委派、转办、加签为增加办理人，减签为减少办理人，超级管理员忽略办理权限校验
 *
 * @author tuoyu
 */
@Slf4j
@LiteflowComponent("taskOpPrepare")
@ConditionalOnEnable
public class TaskOpPrepareComponent extends NodeComponent {

    @Override
    public void process() {
        TaskOperationContext context = getContextBean(TaskOperationContext.class);
        TaskOperationEnum operation = TaskOperationEnum.getByCode(context.getTaskOperation());
        if (operation == null) {
            log.error("不支持的任务操作类型：{}", context.getTaskOperation());
            throw new ServiceException("Invalid operation type " + context.getTaskOperation());
        }
        context.setOperation(operation);
        TaskOperationBo request = context.getTaskOperationBo();
        switch (operation) {
            case DELEGATE_TASK, TRANSFER_TASK -> ValidatorUtils.validate(request, OnCreate.class);
            case ADD_SIGNATURE, REDUCTION_SIGNATURE -> ValidatorUtils.validate(request, OnUpdate.class);
            default -> {
                // 其他操作没有额外的必填项
            }
        }
        FlowParams params = FlowParams.build().message(request.getMessage());
        if (UserContext.isSuperAdmin()) {
            params.ignore(true);
        }
        switch (operation) {
            case DELEGATE_TASK, TRANSFER_TASK -> params.addHandlers(List.of(request.getUserId()));
            case ADD_SIGNATURE -> params.addHandlers(request.getUserIds());
            case REDUCTION_SIGNATURE -> params.reductionHandlers(request.getUserIds());
            default -> {
                // 委派、转办、加签、减签之外的操作不需要办理人参数
            }
        }
        context.setFlowParams(params);
    }

}
