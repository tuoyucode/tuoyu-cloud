package org.tuoyu.workflow.liteflow.start;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;
import org.dromara.warm.flow.core.entity.Definition;
import org.dromara.warm.flow.core.entity.Task;
import org.dromara.warm.flow.core.service.DefService;
import org.dromara.warm.flow.core.service.InsService;
import org.dromara.warm.flow.core.service.TaskService;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.tuoyu.common.core.context.UserContext;
import org.tuoyu.common.core.enums.BusinessStatusEnum;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.workflow.api.domain.RemoteStartProcessReturn;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.domain.FlowInstanceBizExt;
import org.tuoyu.workflow.domain.context.StartProcessContext;
import org.tuoyu.workflow.mapper.FlwInstanceBizExtMapper;

import java.util.List;
import java.util.Objects;

/**
 * 续提交：业务 ID 已有实例（草稿、退回、撤销等状态）时复用它——只有发起人或超级管理员可以重新提交，
 * 且请求的流程编码必须与已有实例的流程相同；合并变量、更新实例与业务扩展，返回当前待办任务
 *
 * @author tuoyu
 */
@RequiredArgsConstructor
@LiteflowComponent("startResume")
@ConditionalOnEnable
public class StartResumeComponent extends NodeComponent {

    private final TaskService taskService;
    private final InsService insService;
    private final FlwInstanceBizExtMapper bizExtMapper;
    private final DefService defService;

    @Override
    public void process() {
        StartProcessContext context = getContextBean(StartProcessContext.class);
        FlowInstance existingInstance = context.getExistingInstance();
        // 已在审批中、已结束的单据不能再次发起
        BusinessStatusEnum.checkStartStatus(existingInstance.getFlowStatus());
        String userId = UserContext.userIdString();
        if (!UserContext.isSuperAdmin() && !Objects.equals(userId, existingInstance.getCreateBy())) {
            throw new ServiceException("权限不足，无法重新提交流程!");
        }
        Definition definition = defService.getById(existingInstance.getDefinitionId());
        if (definition == null) {
            throw new ServiceException("流程定义不存在!");
        }
        String requestedFlowCode = context.getStartProcessBo().getFlowCode();
        if (!definition.getFlowCode().equals(requestedFlowCode)) {
            throw new ServiceException("该单据已发起流程【" + definition.getFlowCode() + "】，不能以流程【"
                + requestedFlowCode + "】重新提交");
        }
        List<Task> tasks = taskService.list(new FlowTask().setInstanceId(existingInstance.getId()));
        if (tasks == null || tasks.isEmpty()) {
            throw new ServiceException("流程实例缺少任务，请检查流程定义配置");
        }
        taskService.mergeVariable(existingInstance, context.getVariables());
        insService.updateById(existingInstance);
        saveBizExt(context, existingInstance);
        RemoteStartProcessReturn result = new RemoteStartProcessReturn();
        result.setProcessInstanceId(tasks.getFirst().getInstanceId());
        result.setTaskId(tasks.getFirst().getId());
        context.setStartProcessReturn(result);
    }

    /**
     * 业务扩展只保留请求中的业务编码与标题，主键、审计字段、删除标志由服务端决定
     */
    private void saveBizExt(StartProcessContext context, FlowInstance existingInstance) {
        FlowInstanceBizExt source = context.getBizExt();
        FlowInstanceBizExt ext = new FlowInstanceBizExt();
        ext.setBusinessCode(source.getBusinessCode());
        ext.setBusinessTitle(source.getBusinessTitle());
        ext.setInstanceId(existingInstance.getId());
        ext.setBusinessId(existingInstance.getBusinessId());
        bizExtMapper.saveOrUpdateByInstanceId(ext);
    }

}
