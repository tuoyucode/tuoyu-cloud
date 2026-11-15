package org.tuoyu.workflow.liteflow.start;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;
import org.dromara.warm.flow.core.dto.FlowParams;
import org.dromara.warm.flow.core.entity.Instance;
import org.dromara.warm.flow.core.entity.Task;
import org.dromara.warm.flow.core.service.InsService;
import org.dromara.warm.flow.core.service.TaskService;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.tuoyu.common.core.enums.BusinessStatusEnum;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.workflow.api.domain.RemoteStartProcessReturn;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.domain.FlowInstanceBizExt;
import org.tuoyu.workflow.domain.bo.StartProcessBo;
import org.tuoyu.workflow.domain.context.StartProcessContext;
import org.tuoyu.workflow.mapper.FlwInstanceBizExtMapper;

import java.util.List;

/**
 * 新启动流程：以草稿状态开启实例，保存业务扩展，校验申请人任务（恰好一个）并构建返回结果
 *
 * @author tuoyu
 */
@RequiredArgsConstructor
@LiteflowComponent("startExecute")
@ConditionalOnEnable
public class StartExecuteComponent extends NodeComponent {

    private final InsService insService;
    private final TaskService taskService;
    private final FlwInstanceBizExtMapper bizExtMapper;

    @Override
    public void process() {
        StartProcessContext context = getContextBean(StartProcessContext.class);
        StartProcessBo request = context.getStartProcessBo();
        FlowParams params = FlowParams.build()
            .handler(request.getHandler())
            .flowCode(request.getFlowCode())
            .variable(context.getVariables())
            .flowStatus(BusinessStatusEnum.DRAFT.getStatus());
        Instance instance = insService.start(context.getBusinessId(), params);
        context.setInstance(instance);
        saveBizExt(context, instance);
        List<Task> tasks = taskService.list(new FlowTask().setInstanceId(instance.getId()));
        if (tasks == null || tasks.isEmpty()) {
            throw new ServiceException("流程启动失败，未生成任务");
        }
        if (tasks.size() > 1) {
            // 第一个环节必须是申请人节点，由引擎生成为唯一待办任务
            throw new ServiceException("请检查流程第一个环节是否为申请人！");
        }
        context.setTaskList(tasks);
        RemoteStartProcessReturn result = new RemoteStartProcessReturn();
        result.setProcessInstanceId(instance.getId());
        result.setTaskId(tasks.getFirst().getId());
        context.setStartProcessReturn(result);
    }

    /**
     * 业务扩展只保留请求中的业务编码与标题，主键、审计字段、删除标志由服务端决定
     */
    private void saveBizExt(StartProcessContext context, Instance instance) {
        FlowInstanceBizExt source = context.getBizExt();
        FlowInstanceBizExt ext = new FlowInstanceBizExt();
        ext.setBusinessCode(source.getBusinessCode());
        ext.setBusinessTitle(source.getBusinessTitle());
        ext.setInstanceId(instance.getId());
        ext.setBusinessId(instance.getBusinessId());
        bizExtMapper.saveOrUpdateByInstanceId(ext);
    }

}
