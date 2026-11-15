package org.tuoyu.workflow.service.impl;

import cn.hutool.core.convert.Convert;
import org.dromara.warm.flow.core.dto.DefJson;
import org.dromara.warm.flow.core.dto.NodeJson;
import org.dromara.warm.flow.core.dto.PromptContent;
import org.dromara.warm.flow.core.enums.NodeType;
import org.dromara.warm.flow.orm.entity.FlowHisTask;
import org.dromara.warm.flow.orm.mapper.FlowHisTaskMapper;
import org.dromara.warm.flow.ui.service.ChartExtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.tuoyu.common.core.service.DictService;
import org.tuoyu.common.core.utils.DateUtils;
import org.tuoyu.common.mybatis.core.query.QueryBuilder;
import org.tuoyu.system.api.RemoteDeptService;
import org.tuoyu.system.api.RemoteUserService;
import org.tuoyu.system.api.domain.vo.RemoteUserVo;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.constant.FlowConstant;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 流程图提示：节点悬浮时显示每个审批人的办理情况（账号、审批状态、耗时与办理时间）。
 * 提示内容需要查询历史任务与用户信息，可经 {@code warm-flow.node-tooltip} 关闭
 *
 * @author tuoyu
 */
@ConditionalOnEnable
@Service
public class FlwChartExtServiceImpl implements ChartExtService {

    private final FlowHisTaskMapper flowHisTaskMapper;
    private final DictService dictService;
    private final RemoteUserService remoteUserService;
    private final RemoteDeptService remoteDeptService;
    private final boolean nodeTooltip;

    public FlwChartExtServiceImpl(org.dromara.warm.flow.orm.mapper.FlowHisTaskMapper flowHisTaskMapper,
                                  DictService dictService, RemoteUserService remoteUserService,
                                  RemoteDeptService remoteDeptService,
                                  @Value("${warm-flow.node-tooltip:true}") boolean nodeTooltip) {
        this.flowHisTaskMapper = flowHisTaskMapper;
        this.dictService = dictService;
        this.remoteUserService = remoteUserService;
        this.remoteDeptService = remoteDeptService;
        this.nodeTooltip = nodeTooltip;
    }

    /**
     * 初始化提示内容：顶部为流程名称，每个节点第一行为任务名称
     */
    @Override
    public void initPromptContent(DefJson defJson) {
        if (!nodeTooltip) {
            return;
        }
        defJson.setTopText("流程名称: " + defJson.getFlowName());
        for (NodeJson node : defJson.getNodeList()) {
            PromptContent promptContent = new PromptContent();
            promptContent.setInfo(new ArrayList<>(List.of(
                new PromptContent.InfoItem().setPrefix("任务名称: ").setContent(node.getNodeName()))));
            promptContent.setDialogStyle(dialogStyle());
            node.setPromptContent(promptContent);
        }
    }

    /**
     * 按节点追加审批人的办理情况：同一审批人只取最近一次办理
     */
    @Override
    public void execute(DefJson defJson) {
        if (!nodeTooltip) {
            return;
        }
        List<FlowHisTask> hisTasks = flowHisTaskMapper.selectList(QueryBuilder.lambda(FlowHisTask.class)
            .eq(FlowHisTask::getInstanceId, defJson.getInstance().getId())
            .eq(FlowHisTask::getNodeType, NodeType.BETWEEN.getKey())
            .orderByDesc(FlowHisTask::getUpdateTime)
            .build());
        if (hisTasks.isEmpty()) {
            return;
        }
        Map<String, List<FlowHisTask>> hisTasksByNode = hisTasks.stream()
            .collect(Collectors.groupingBy(FlowHisTask::getNodeCode, LinkedHashMap::new, Collectors.toList()));
        Set<Long> approverIds = hisTasks.stream().map(FlowHisTask::getApprover).map(Convert::toLong)
            .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, RemoteUserVo> users = approverIds.isEmpty() ? Map.of()
            : remoteUserService.selectListByIds(approverIds).stream()
                .collect(Collectors.toMap(RemoteUserVo::getUserId, Function.identity(), (first, second) -> first));
        Set<Long> deptIds = users.values().stream().map(RemoteUserVo::getDeptId).filter(Objects::nonNull)
            .collect(Collectors.toSet());
        Map<Long, String> deptNames = deptIds.isEmpty() ? Map.of() : remoteDeptService.selectDeptNamesByIds(deptIds);
        Map<String, String> statusLabels = dictService.getAllDictByDictType(FlowConstant.WF_TASK_STATUS);

        for (NodeJson node : defJson.getNodeList()) {
            List<FlowHisTask> nodeTasks = hisTasksByNode.get(node.getNodeCode());
            if (nodeTasks == null || node.getPromptContent() == null) {
                continue;
            }
            appendApproverInfo(node.getPromptContent(), nodeTasks, users, deptNames, statusLabels);
        }
    }

    /**
     * 同一审批人只取 updateTime 最新的一条（查询按 updateTime 降序，保持首次出现的顺序）
     */
    private void appendApproverInfo(PromptContent promptContent, List<FlowHisTask> nodeTasks,
                                    Map<Long, RemoteUserVo> users, Map<Long, String> deptNames,
                                    Map<String, String> statusLabels) {
        Set<Long> appendedApprovers = new LinkedHashSet<>();
        List<PromptContent.InfoItem> info = promptContent.getInfo();
        for (FlowHisTask hisTask : nodeTasks) {
            Long approverId = Convert.toLong(hisTask.getApprover());
            if (approverId == null || !appendedApprovers.add(approverId)) {
                continue;
            }
            RemoteUserVo user = users.get(approverId);
            if (user == null) {
                continue;
            }
            String deptName = user.getDeptId() == null ? "" : deptNames.getOrDefault(user.getDeptId(), "");
            Date updateTime = hisTask.getUpdateTime();
            info.add(new PromptContent.InfoItem().setPrefix("👥 " + user.getNickName() + "（" + deptName + "）"));
            info.add(new PromptContent.InfoItem().setPrefix("用户账号: ").setContent(user.getUserName()));
            info.add(new PromptContent.InfoItem().setPrefix("审批状态: ")
                .setContent(statusLabels.get(hisTask.getFlowStatus())));
            info.add(new PromptContent.InfoItem().setPrefix("审批耗时: ")
                .setContent(DateUtils.formatBetweenBySecond(updateTime, hisTask.getCreateTime())));
            info.add(new PromptContent.InfoItem().setPrefix("办理时间: ")
                .setContent(DateUtils.formatDateTime(updateTime)));
        }
    }

    /**
     * 弹窗样式：宽度与背景，前端悬浮窗按它渲染
     */
    private static Map<String, Object> dialogStyle() {
        Map<String, Object> style = new LinkedHashMap<>(4);
        style.put("width", "600px");
        style.put("background", "#fff");
        return style;
    }

}
