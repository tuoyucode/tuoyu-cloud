package org.tuoyu.workflow.domain.context;

import lombok.Data;
import org.dromara.warm.flow.core.dto.FlowParams;
import org.dromara.warm.flow.core.entity.Task;
import org.dromara.warm.flow.orm.entity.FlowNode;
import org.tuoyu.workflow.common.enums.TaskOperationEnum;
import org.tuoyu.workflow.domain.bo.TaskOperationBo;

/**
 * 任务操作（委派、转办、加签、减签）链路上下文：各节点把解析出的操作类型、
 * 构建的参数、加载的任务与节点放入其中，供后续节点使用
 *
 * @author tuoyu
 */
@Data
public class TaskOperationContext {

    /**
     * 任务操作请求
     */
    private final TaskOperationBo taskOperationBo;

    /**
     * 操作类型编码（接口传入）
     */
    private final String taskOperation;

    /**
     * 解析出的操作类型
     */
    private TaskOperationEnum operation;

    /**
     * 构建好的操作参数
     */
    private FlowParams flowParams;

    /**
     * 操作的任务
     */
    private Task task;

    /**
     * 任务所在的流程节点
     */
    private FlowNode flowNode;

    /**
     * 流程引擎执行结果
     */
    private boolean result;

}
