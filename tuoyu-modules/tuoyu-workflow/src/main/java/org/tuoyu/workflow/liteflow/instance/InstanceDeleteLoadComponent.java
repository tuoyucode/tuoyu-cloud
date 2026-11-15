package org.tuoyu.workflow.liteflow.instance;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.dromara.warm.flow.orm.mapper.FlowInstanceMapper;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.domain.context.InstanceDeleteContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 删除流程实例链路的加载节点：按业务 ID 或实例 ID 读出待删除的实例。
 * 没有实例时不再走后续节点（业务数据删除时没有对应的流程实例不算失败）
 *
 * @author tuoyu
 */
@Slf4j
@RequiredArgsConstructor
@LiteflowComponent("instanceDeleteLoad")
@ConditionalOnEnable
public class InstanceDeleteLoadComponent extends NodeComponent {

    private final FlowInstanceMapper flowInstanceMapper;

    @Override
    public void process() {
        InstanceDeleteContext context = getContextBean(InstanceDeleteContext.class);
        List<FlowInstance> instances = load(context);
        if (instances == null || instances.isEmpty()) {
            log.warn("没有找到要删除的流程实例：businessIds={}，instanceIds={}",
                context.getBusinessIds(), context.getInstanceIds());
            context.setResult(false);
            return;
        }
        context.setFlowInstances(instances);
        context.setDeleteInstanceIds(deleteIds(context, instances));
    }

    private List<FlowInstance> load(InstanceDeleteContext context) {
        if (context.getBusinessIds() != null && !context.getBusinessIds().isEmpty()) {
            List<FlowInstance> instances = flowInstanceMapper.selectList(Wrappers.lambdaQuery(FlowInstance.class)
                .in(FlowInstance::getBusinessId, context.getBusinessIds()));
            return instances == null ? List.of() : instances;
        }
        if (context.getInstanceIds() == null || context.getInstanceIds().isEmpty()) {
            return List.of();
        }
        List<FlowInstance> instances = flowInstanceMapper.selectByIds(context.getInstanceIds());
        return instances == null ? List.of() : instances;
    }

    /**
     * 按实例 ID 删除时给定的 ID 全部删除（含已经不存在的）；按业务 ID 删除时只删除查到的实例
     */
    private List<Long> deleteIds(InstanceDeleteContext context, List<FlowInstance> instances) {
        if (context.getBusinessIds() == null || context.getBusinessIds().isEmpty()) {
            List<Long> ids = new ArrayList<>();
            for (Long instanceId : context.getInstanceIds()) {
                if (instanceId != null) {
                    ids.add(instanceId);
                }
            }
            return ids;
        }
        return instances.stream()
            .map(FlowInstance::getId)
            .filter(Objects::nonNull)
            .toList();
    }

}
