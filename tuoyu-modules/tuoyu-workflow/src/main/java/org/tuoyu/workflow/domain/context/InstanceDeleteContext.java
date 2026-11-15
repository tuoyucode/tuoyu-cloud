package org.tuoyu.workflow.domain.context;

import lombok.AccessLevel;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.dromara.warm.flow.orm.entity.FlowInstance;

import java.util.Collection;
import java.util.List;

/**
 * 删除流程实例链路上下文：进入链路时按业务 ID 或实例 ID 指定要删除的实例，
 * 加载节点写入查到的实例与待删除清单，事件与执行节点按它处理，最后写入结果
 *
 * @author tuoyu
 */
@Data
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public class InstanceDeleteContext {

    /**
     * 按业务 ID 删除（与 {@link #instanceIds} 互斥，二选一）
     */
    private final List<String> businessIds;

    /**
     * 按实例 ID 删除
     */
    private final Collection<Long> instanceIds;

    /**
     * 删除的是已结束（历史）的实例：实例已不在运行中，只清理任务、历史任务、办理人与实例本身
     */
    private final boolean history;

    /**
     * 加载到的流程实例（发布删除事件需要它的流程定义与发起人）
     */
    private List<FlowInstance> flowInstances;

    /**
     * 实际要删除的实例 ID：按业务 ID 删除时为查到的实例 ID，按实例 ID 删除时为给定的全部 ID
     */
    private List<Long> deleteInstanceIds;

    /**
     * 是否删除了实例；没有加载到实例时为 false（业务数据删除时没有对应的流程实例不算失败）
     */
    private boolean result;

    /**
     * 按业务 ID 删除
     *
     * @param businessIds 业务 ID
     * @return 上下文
     */
    public static InstanceDeleteContext byBusinessIds(List<String> businessIds) {
        return new InstanceDeleteContext(businessIds, null, false);
    }

    /**
     * 按实例 ID 删除运行中的实例
     *
     * @param instanceIds 实例 ID
     * @return 上下文
     */
    public static InstanceDeleteContext byInstanceIds(Collection<Long> instanceIds) {
        return new InstanceDeleteContext(null, instanceIds, false);
    }

    /**
     * 按实例 ID 删除已结束的实例
     *
     * @param instanceIds 实例 ID
     * @return 上下文
     */
    public static InstanceDeleteContext byHistoryInstanceIds(Collection<Long> instanceIds) {
        return new InstanceDeleteContext(null, instanceIds, true);
    }

}
