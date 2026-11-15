package org.tuoyu.workflow.domain.context;

import lombok.Data;
import org.dromara.warm.flow.core.dto.FlowParams;
import org.dromara.warm.flow.core.entity.Instance;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.tuoyu.workflow.domain.bo.CompleteTaskBo;

/**
 * 办理任务链路上下文：携带请求对象，各节点把加载到的任务、实例与构建的办理参数放入其中，
 * 供后续节点与自动审批复用
 *
 * @author tuoyu
 */
@Data
public class CompleteTaskContext {

    /**
     * 办理任务请求
     */
    private final CompleteTaskBo completeTaskBo;

    /**
     * 办理的任务
     */
    private FlowTask flowTask;

    /**
     * 任务所属的流程实例
     */
    private Instance instance;

    /**
     * 构建好的办理参数
     */
    private FlowParams flowParams;

    /**
     * 流程实例是否开启自动审批
     */
    private Boolean autoPass;

}
