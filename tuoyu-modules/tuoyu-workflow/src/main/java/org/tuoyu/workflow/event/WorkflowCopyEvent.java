package org.tuoyu.workflow.event;

import org.dromara.warm.flow.core.entity.Task;
import org.tuoyu.workflow.domain.bo.FlowCopyBo;

import java.util.List;

/**
 * 本次办理需要登记的抄送名单：全局监听在办理事务中发布，由任务服务生成为抄送历史记录
 *
 * @param task         办理的任务
 * @param flowCopyList 抄送名单
 * @author tuoyu
 */
public record WorkflowCopyEvent(Task task, List<FlowCopyBo> flowCopyList) {

    public WorkflowCopyEvent {
        if (flowCopyList != null && !flowCopyList.isEmpty()) {
            flowCopyList = List.copyOf(flowCopyList);
        }
    }

}
