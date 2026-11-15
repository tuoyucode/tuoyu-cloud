package org.tuoyu.workflow.liteflow.operation;

import cn.hutool.core.convert.Convert;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;
import org.tuoyu.common.core.utils.StringUtils;
import org.tuoyu.system.api.RemoteUserService;
import org.tuoyu.system.api.domain.vo.RemoteUserVo;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.constant.FlowConstant;
import org.tuoyu.workflow.domain.bo.TaskOperationBo;
import org.tuoyu.workflow.domain.context.TaskOperationContext;
import org.tuoyu.workflow.service.IFlwCommonService;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

/**
 * 任务操作通知：把操作告知接收人（委派、转办的 userId 与加签、减签的 userIds），
 * 跳转到我的待办；没有意见时使用默认内容
 *
 * @author tuoyu
 */
@RequiredArgsConstructor
@LiteflowComponent("taskOpNotify")
@ConditionalOnEnable
public class TaskOpNotifyComponent extends NodeComponent {

    private final IFlwCommonService flwCommonService;
    private final RemoteUserService remoteUserService;

    @Override
    public void process() {
        TaskOperationContext context = getContextBean(TaskOperationContext.class);
        TaskOperationBo request = context.getTaskOperationBo();
        LinkedHashSet<Long> receiverIds = new LinkedHashSet<>();
        if (StringUtils.isNotBlank(request.getUserId())) {
            receiverIds.add(Convert.toLong(request.getUserId(), null));
        }
        if (request.getUserIds() != null) {
            request.getUserIds().stream()
                .filter(StringUtils::isNotBlank)
                .map(id -> Convert.toLong(id, null))
                .filter(Objects::nonNull)
                .forEach(receiverIds::add);
        }
        receiverIds.remove(null);
        if (receiverIds.isEmpty()) {
            return;
        }
        List<RemoteUserVo> receivers = remoteUserService.selectListByIds(receiverIds);
        String operationDesc = context.getOperation().getDesc();
        String content = StringUtils.isBlank(request.getMessage())
            ? "单据「" + operationDesc + "」通知" : request.getMessage();
        flwCommonService.sendMessage(request.getMessageType(), content, "单据「" + operationDesc + "」提醒",
            receivers, FlowConstant.PATH_TASK_WAITING);
    }

}
