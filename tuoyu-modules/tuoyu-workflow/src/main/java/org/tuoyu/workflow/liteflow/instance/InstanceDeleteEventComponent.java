package org.tuoyu.workflow.liteflow.instance;

import cn.dev33.satoken.stp.StpUtil;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.warm.flow.core.entity.Definition;
import org.dromara.warm.flow.core.service.DefService;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.tuoyu.common.core.context.CurrentUser;
import org.tuoyu.common.core.context.UserContext;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.domain.context.InstanceDeleteContext;
import org.tuoyu.workflow.handler.FlowProcessEventHandler;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 删除流程实例链路的权限校验与事件节点：先对全部实例做权限校验（只要有不允许删除的实例就不发布任何事件），
 * 再按流程定义编码为每个实例发布删除事件（在删除事务提交后发布，回滚时不发布）
 *
 * @author tuoyu
 */
@Slf4j
@RequiredArgsConstructor
@LiteflowComponent("instanceDeleteEvent")
@ConditionalOnEnable
public class InstanceDeleteEventComponent extends NodeComponent {

    private static final String DENY_MESSAGE = "权限不足，无法删除流程实例信息!";

    private static final String REMOVE_PERMISSION = "workflow:instance:remove";

    private final DefService defService;

    private final FlowProcessEventHandler flowProcessEventHandler;

    @Override
    public void process() {
        InstanceDeleteContext context = getContextBean(InstanceDeleteContext.class);
        checkPermission(context);
        publishEvents(context);
    }

    /**
     * 超级管理员与有流程实例删除权限的用户可以删除任何人的实例，其他用户只能删除自己发起的实例
     */
    private void checkPermission(InstanceDeleteContext context) {
        CurrentUser user = UserContext.current().orElse(null);
        if (user == null) {
            throw new ServiceException(DENY_MESSAGE);
        }
        if (user.isSuperAdmin() || StpUtil.hasPermission(REMOVE_PERMISSION)) {
            return;
        }
        String userId = user.getUserId() == null ? null : user.getUserId().toString();
        for (FlowInstance instance : context.getFlowInstances()) {
            if (userId == null || !userId.equals(instance.getCreateBy())) {
                throw new ServiceException(DENY_MESSAGE);
            }
        }
    }

    private void publishEvents(InstanceDeleteContext context) {
        Set<Long> definitionIds = context.getFlowInstances().stream()
            .map(FlowInstance::getDefinitionId)
            .filter(Objects::nonNull)
            .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, Definition> definitions = definitionIds.isEmpty() ? Map.of()
            : defService.getByIds(definitionIds).stream()
                .filter(definition -> definition != null && definition.getId() != null)
                .collect(Collectors.toMap(Definition::getId, Function.identity(), (first, second) -> first));
        for (FlowInstance instance : context.getFlowInstances()) {
            Definition definition = instance.getDefinitionId() == null ? null
                : definitions.get(instance.getDefinitionId());
            if (definition == null) {
                log.warn("流程实例 {} 的流程定义不存在，跳过删除事件", instance.getId());
                continue;
            }
            flowProcessEventHandler.processDeleteHandler(definition.getFlowCode(), instance.getBusinessId());
        }
    }

}
