package org.tuoyu.workflow.liteflow.complete;

import cn.hutool.core.lang.Dict;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;
import org.dromara.warm.flow.core.entity.Instance;
import org.dromara.warm.flow.orm.entity.FlowNode;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.dromara.warm.flow.orm.mapper.FlowNodeMapper;
import org.dromara.warm.flow.orm.mapper.FlowTaskMapper;
import org.dromara.warm.flow.core.service.InsService;
import org.tuoyu.common.core.enums.BusinessStatusEnum;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.core.utils.StringUtils;
import org.tuoyu.common.json.utils.JsonUtils;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.constant.FlowConstant;
import org.tuoyu.workflow.common.enums.ButtonPermissionEnum;
import org.tuoyu.workflow.domain.bo.CompleteTaskBo;
import org.tuoyu.workflow.domain.context.CompleteTaskContext;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * 办理准备：加载任务与实例，把请求中的抄送人、消息类型、通知放入流程变量并去掉保留变量
 * （发起人、部门、业务 ID、业务编码、自动审批、申请人提交由服务端控制，办理人不能借请求改写），
 * 草稿、撤销、退回状态再次办理时标记为申请人提交；弹窗选择的下一节点办理人只在当前节点
 * 开启“弹窗选人”按钮时接受，转为“pass:变量名”“back:变量名”两个变量
 *
 * @author tuoyu
 */
@RequiredArgsConstructor
@LiteflowComponent("completePrepare")
@ConditionalOnEnable
public class CompletePrepareComponent extends NodeComponent {

    /**
     * 保留变量：由服务端在启动时设置，办理人不能改写
     */
    private static final List<String> RESERVED_VARIABLES = List.of(FlowConstant.INITIATOR,
        FlowConstant.INITIATOR_DEPT_ID, FlowConstant.BUSINESS_ID, FlowConstant.BUSINESS_CODE,
        FlowConstant.AUTO_PASS, FlowConstant.SUBMIT);

    private final FlowTaskMapper flowTaskMapper;
    private final InsService insService;
    private final FlowNodeMapper flowNodeMapper;

    @Override
    public void process() {
        CompleteTaskContext context = getContextBean(CompleteTaskContext.class);
        CompleteTaskBo request = context.getCompleteTaskBo();
        FlowTask task = flowTaskMapper.selectById(request.getTaskId());
        if (task == null) {
            throw new ServiceException("流程任务不存在或任务已审批！");
        }
        Instance instance = insService.getById(task.getInstanceId());
        if (instance == null) {
            throw new ServiceException("流程实例不存在");
        }
        context.setFlowTask(task);
        context.setInstance(instance);
        Map<String, Object> variables = request.getVariables();
        RESERVED_VARIABLES.forEach(variables::remove);
        variables.put(FlowConstant.FLOW_COPY_LIST, request.getFlowCopyList());
        variables.put(FlowConstant.MESSAGE_TYPE, request.getMessageType());
        variables.put(FlowConstant.MESSAGE_NOTICE, request.getNotice());
        if (BusinessStatusEnum.isDraftOrCancelOrBack(instance.getFlowStatus())) {
            // 草稿、撤销、退回后再次办理等同于重新提交，条件表达式据此识别提交分支
            variables.put(FlowConstant.SUBMIT, true);
        }
        applyAssigneeMap(context, task, instance, variables);
    }

    /**
     * 弹窗选择的办理人转为引擎按“状态:变量名”读取的两个变量；实例中已有该变量时与原值取并集。
     * 只有当前任务所在节点开启了“弹窗选人”按钮时才接受，避免办理人越过节点配置指定下一环节办理人
     */
    private void applyAssigneeMap(CompleteTaskContext context, FlowTask task, Instance instance,
                                  Map<String, Object> variables) {
        Map<String, Object> assigneeMap = context.getCompleteTaskBo().getAssigneeMap();
        if (assigneeMap == null || assigneeMap.isEmpty()) {
            return;
        }
        if (!popButtonEnabled(task)) {
            throw new ServiceException("当前节点未开启弹窗选人，不能指定下一节点的办理人");
        }
        Map<String, Object> instanceVariables = instance.getVariableMap();
        for (Map.Entry<String, Object> entry : assigneeMap.entrySet()) {
            String name = entry.getKey();
            String requested = entry.getValue() == null ? StringUtils.EMPTY : String.valueOf(entry.getValue());
            Object existing = instanceVariables == null ? null : instanceVariables.get(name);
            String value = existing == null || StringUtils.isBlank(String.valueOf(existing)) ? requested
                : mergeIds(existing, requested);
            variables.put("pass:" + name, value);
            variables.put("back:" + name, value);
        }
    }

    /**
     * 当前任务所在节点是否开启“弹窗选人”按钮
     */
    private boolean popButtonEnabled(FlowTask task) {
        FlowNode node = flowNodeMapper.selectOne(Wrappers.lambdaQuery(FlowNode.class)
            .eq(FlowNode::getNodeCode, task.getNodeCode())
            .eq(FlowNode::getDefinitionId, task.getDefinitionId()));
        if (node == null || StringUtils.isBlank(node.getExt())) {
            return false;
        }
        List<Dict> items = JsonUtils.parseArrayMap(node.getExt());
        if (items == null) {
            return false;
        }
        for (Dict item : items) {
            if (ButtonPermissionEnum.class.getSimpleName().equals(item.getStr("code"))) {
                return StringUtils.str2Set(item.getStr("value"), ",")
                    .contains(ButtonPermissionEnum.POP.getValue());
            }
        }
        return false;
    }

    /**
     * 已有值与请求值的并集（都按逗号拆分、去空白、丢弃空项），逗号连接
     */
    private String mergeIds(Object existing, String requested) {
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        for (String id : String.valueOf(existing).split(",")) {
            String trimmed = id.trim();
            if (!trimmed.isEmpty()) {
                ids.add(trimmed);
            }
        }
        for (String id : requested.split(",")) {
            String trimmed = id.trim();
            if (!trimmed.isEmpty()) {
                ids.add(trimmed);
            }
        }
        return String.join(",", ids);
    }

}
