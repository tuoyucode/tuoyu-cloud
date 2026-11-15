package org.tuoyu.workflow.liteflow.operation;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;
import org.dromara.warm.flow.core.enums.CooperateType;
import org.dromara.warm.flow.core.entity.Task;
import org.dromara.warm.flow.core.service.TaskService;
import org.dromara.warm.flow.orm.entity.FlowNode;
import org.dromara.warm.flow.orm.mapper.FlowNodeMapper;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.enums.TaskOperationEnum;
import org.tuoyu.workflow.domain.context.TaskOperationContext;

/**
 * 任务操作加载：读取任务与其所在节点；加签、减签只用于会签或票签节点（或签节点没有会签票签的概念）
 *
 * @author tuoyu
 */
@RequiredArgsConstructor
@LiteflowComponent("taskOpLoad")
@ConditionalOnEnable
public class TaskOpLoadComponent extends NodeComponent {

    private final TaskService taskService;
    private final FlowNodeMapper flowNodeMapper;

    @Override
    public void process() {
        TaskOperationContext context = getContextBean(TaskOperationContext.class);
        Task task = taskService.getById(context.getTaskOperationBo().getTaskId());
        if (task == null) {
            throw new ServiceException("任务不存在！");
        }
        FlowNode node = flowNodeMapper.selectOne(Wrappers.lambdaQuery(FlowNode.class)
            .eq(FlowNode::getNodeCode, task.getNodeCode())
            .eq(FlowNode::getDefinitionId, task.getDefinitionId()));
        if (node == null) {
            throw new ServiceException("流程节点不存在");
        }
        TaskOperationEnum operation = context.getOperation();
        if ((operation == TaskOperationEnum.ADD_SIGNATURE || operation == TaskOperationEnum.REDUCTION_SIGNATURE)
            && CooperateType.isOrSign(node.getNodeRatio())) {
            throw new ServiceException(task.getNodeName() + "不是会签或票签节点！");
        }
        context.setTask(task);
        context.setFlowNode(node);
    }

}
