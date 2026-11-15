package org.tuoyu.workflow.service.impl;

import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.convert.Convert;
import com.baomidou.lock.annotation.Lock4j;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.warm.flow.core.FlowEngine;
import org.dromara.warm.flow.core.constant.ExceptionCons;
import org.dromara.warm.flow.core.dto.FlowCombine;
import org.dromara.warm.flow.core.dto.FlowParams;
import org.dromara.warm.flow.core.entity.Definition;
import org.dromara.warm.flow.core.entity.HisTask;
import org.dromara.warm.flow.core.entity.Instance;
import org.dromara.warm.flow.core.entity.Node;
import org.dromara.warm.flow.core.entity.Skip;
import org.dromara.warm.flow.core.entity.Task;
import org.dromara.warm.flow.core.entity.User;
import org.dromara.warm.flow.core.enums.NodeType;
import org.dromara.warm.flow.core.enums.UserType;
import org.dromara.warm.flow.core.exception.FlowException;
import org.dromara.warm.flow.core.service.DefService;
import org.dromara.warm.flow.core.service.HisTaskService;
import org.dromara.warm.flow.core.service.InsService;
import org.dromara.warm.flow.core.service.NodeService;
import org.dromara.warm.flow.core.service.TaskService;
import org.dromara.warm.flow.core.utils.ExpressionUtil;
import org.dromara.warm.flow.orm.entity.FlowHisTask;
import org.dromara.warm.flow.orm.entity.FlowNode;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.dromara.warm.flow.orm.entity.FlowUser;
import org.dromara.warm.flow.orm.mapper.FlowHisTaskMapper;
import org.dromara.warm.flow.orm.mapper.FlowNodeMapper;
import org.dromara.warm.flow.orm.mapper.FlowTaskMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.tuoyu.common.core.domain.PageResult;
import org.tuoyu.common.core.context.UserContext;
import org.tuoyu.common.core.enums.BusinessStatusEnum;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.core.utils.StringUtils;
import org.tuoyu.common.liteflow.utils.LiteFlowUtils;
import org.tuoyu.common.mybatis.core.page.PageParam;
import org.tuoyu.common.mybatis.core.page.PageResults;
import org.tuoyu.common.mybatis.utils.IdGeneratorUtil;
import org.tuoyu.system.api.RemoteUserService;
import org.tuoyu.system.api.domain.vo.RemoteUserVo;
import org.tuoyu.workflow.api.domain.RemoteStartProcessReturn;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.constant.FlowConstant;
import org.tuoyu.workflow.common.enums.TaskAssigneeType;
import org.tuoyu.workflow.common.enums.TaskStatusEnum;
import org.tuoyu.workflow.domain.bo.BackProcessBo;
import org.tuoyu.workflow.domain.bo.CompleteTaskBo;
import org.tuoyu.workflow.domain.bo.FlowCopyBo;
import org.tuoyu.workflow.domain.bo.FlowNextNodeBo;
import org.tuoyu.workflow.domain.bo.FlowTaskBo;
import org.tuoyu.workflow.domain.bo.FlowTerminationBo;
import org.tuoyu.workflow.domain.bo.FlowUrgeTaskBo;
import org.tuoyu.workflow.domain.bo.StartProcessBo;
import org.tuoyu.workflow.domain.bo.TaskOperationBo;
import org.tuoyu.workflow.domain.context.CompleteTaskContext;
import org.tuoyu.workflow.domain.context.StartProcessContext;
import org.tuoyu.workflow.domain.context.TaskOperationContext;
import org.tuoyu.workflow.domain.vo.FlowCopyVo;
import org.tuoyu.workflow.domain.vo.FlowHisTaskVo;
import org.tuoyu.workflow.domain.vo.FlowTaskVo;
import org.tuoyu.workflow.domain.vo.NodeExtVo;
import org.tuoyu.workflow.mapper.FlwCategoryMapper;
import org.tuoyu.workflow.mapper.FlwHisTaskMapper;
import org.tuoyu.workflow.mapper.FlwTaskMapper;
import org.tuoyu.workflow.service.IFlwCommonService;
import org.tuoyu.workflow.service.IFlwNodeExtService;
import org.tuoyu.workflow.service.IFlwTaskAssigneeService;
import org.tuoyu.workflow.service.IFlwTaskService;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.StringJoiner;
import java.util.stream.Collectors;

/**
 * 流程任务服务：启动、办理、任务操作经 LiteFlow 链路执行（同一业务 ID 的启动、同一任务的办理
 * 分别加分布式锁，防止并发重复办理）；查询按当前用户区分我的与全部的；读取任务详情时校验
 * 当前用户与任务的办理关系（办理人、抄送人、发起人）或任务管理权限
 *
 * @author tuoyu
 */
@Slf4j
@RequiredArgsConstructor
@Service
@ConditionalOnEnable
public class FlwTaskServiceImpl implements IFlwTaskService {

    private static final String CHAIN_START = "startProcessChain";
    private static final String CHAIN_COMPLETE = "completeTaskChain";
    private static final String CHAIN_TASK_OPERATION = "taskOperationChain";

    private final TaskService taskService;
    private final InsService insService;
    private final DefService defService;
    private final HisTaskService hisTaskService;
    private final NodeService nodeService;
    private final FlowTaskMapper flowTaskMapper;
    private final FlowHisTaskMapper flowHisTaskMapper;
    private final FlwTaskMapper flwTaskMapper;
    private final FlwHisTaskMapper flwHisTaskMapper;
    private final FlwCategoryMapper flwCategoryMapper;
    private final FlowNodeMapper flowNodeMapper;
    private final IFlwTaskAssigneeService flwTaskAssigneeService;
    private final IFlwCommonService flwCommonService;
    private final IFlwNodeExtService flwNodeExtService;
    private final RemoteUserService remoteUserService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Lock4j(keys = {"#startProcessBo.flowCode + #startProcessBo.businessId"})
    public RemoteStartProcessReturn startWorkFlow(StartProcessBo startProcessBo) {
        StartProcessContext context = new StartProcessContext(startProcessBo);
        LiteFlowUtils.execute(CHAIN_START, context);
        return context.getStartProcessReturn();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Lock4j(keys = {"#completeTaskBo.taskId"})
    public void completeTask(CompleteTaskBo completeTaskBo) {
        LiteFlowUtils.execute(CHAIN_COMPLETE, new CompleteTaskContext(completeTaskBo));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void taskOperation(TaskOperationBo bo, String taskOperation) {
        TaskOperationContext context = new TaskOperationContext(bo, taskOperation);
        LiteFlowUtils.execute(CHAIN_TASK_OPERATION, context);
        if (!context.isResult()) {
            throw new ServiceException(context.getOperation().getDesc() + "失败，任务未更新");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setCopy(Task task, List<FlowCopyBo> flowCopyList) {
        if (flowCopyList == null || flowCopyList.isEmpty()) {
            return;
        }
        List<FlowHisTask> hisTasks = flowHisTaskMapper.selectList(Wrappers.lambdaQuery(FlowHisTask.class)
            .eq(FlowHisTask::getTaskId, task.getId()));
        if (hisTasks == null || hisTasks.isEmpty()) {
            throw new ServiceException("流程历史任务不存在，无法添加抄送记录");
        }
        FlowHisTask hisTask = hisTasks.getFirst();
        Long newTaskId = IdGeneratorUtil.nextLongId();
        task.setId(newTaskId);
        task.setNodeName("【抄送】" + task.getNodeName());
        FlowNode node = new FlowNode();
        node.setNodeCode(hisTask.getTargetNodeCode());
        node.setNodeName(hisTask.getTargetNodeName());
        String nickNames = flowCopyList.stream()
            .map(FlowCopyBo::getNickName)
            .filter(StringUtils::isNotBlank)
            .collect(Collectors.joining(","));
        HisTask copyHisTask = hisTaskService.setSkipHisTask(task, node, FlowParams.build()
            .skipType("NONE")
            .hisStatus(TaskStatusEnum.COPY.getStatus())
            .message("【抄送给】" + nickNames));
        // 抄送记录排在办理记录之前，便于按时间顺序展示
        Date beforeHandled = new Date(hisTask.getUpdateTime().getTime() - 1000);
        copyHisTask.setCreateTime(beforeHandled);
        copyHisTask.setUpdateTime(beforeHandled);
        hisTaskService.save(copyHisTask);
        List<User> copyUsers = flowCopyList.stream()
            .<User>map(copy -> new FlowUser()
                .setType(TaskAssigneeType.COPY.getCode())
                .setProcessedBy(String.valueOf(copy.getUserId()))
                .setAssociated(newTaskId))
            .collect(Collectors.toList());
        FlowEngine.userService().saveBatch(copyUsers);
        List<Long> userIds = flowCopyList.stream()
            .map(FlowCopyBo::getUserId)
            .filter(Objects::nonNull)
            .toList();
        flwCommonService.sendMessage(List.of("1"), "您收到一条新的流程抄送，请及时查看。", "单据抄送提醒",
            remoteUserService.selectListByIds(userIds), FlowConstant.PATH_TASK_COPY);
    }

    @Override
    public PageResult<FlowTaskVo> pageByTaskWait(FlowTaskBo bo, PageParam pageParam) {
        String userId = UserContext.require().getUserId().toString();
        Page<FlowTaskVo> page = flwTaskMapper.getListRunTask(pageParam.toPage(FlowTask.class, "t"), bo,
            categoryIds(bo), userId);
        fillAssignees(page);
        return PageResults.of(page);
    }

    @Override
    public PageResult<FlowTaskVo> pageByAllTaskWait(FlowTaskBo bo, PageParam pageParam) {
        Page<FlowTaskVo> page = flwTaskMapper.getListRunTask(pageParam.toPage(FlowTask.class, "t"), bo,
            categoryIds(bo), null);
        fillAssignees(page);
        return PageResults.of(page);
    }

    @Override
    public PageResult<FlowHisTaskVo> pageByTaskFinish(FlowTaskBo bo, PageParam pageParam) {
        String userId = UserContext.require().getUserId().toString();
        Page<FlowHisTaskVo> page = flwHisTaskMapper.getListFinishTask(pageParam.toPage(FlowHisTask.class, "a"), bo,
            categoryIds(bo), userId);
        return PageResults.of(page);
    }

    @Override
    public PageResult<FlowHisTaskVo> pageByAllTaskFinish(FlowTaskBo bo, PageParam pageParam) {
        Page<FlowHisTaskVo> page = flwHisTaskMapper.getListFinishTask(pageParam.toPage(FlowHisTask.class, "a"), bo,
            categoryIds(bo), null);
        return PageResults.of(page);
    }

    @Override
    public PageResult<FlowTaskVo> pageByTaskCopy(FlowTaskBo bo, PageParam pageParam) {
        String userId = UserContext.require().getUserId().toString();
        Page<FlowTaskVo> page = flwTaskMapper.getTaskCopyByPage(pageParam.toPage(FlowUser.class, "a"), bo,
            categoryIds(bo), userId);
        return PageResults.of(page);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateAssignee(List<Long> taskIdList, String userId) {
        if (taskIdList == null || taskIdList.isEmpty()) {
            throw new ServiceException("请选择要修改办理人的任务");
        }
        List<FlowTask> tasks = flowTaskMapper.selectList(Wrappers.lambdaQuery(FlowTask.class)
            .in(FlowTask::getId, taskIdList));
        if (tasks == null || tasks.isEmpty()) {
            return;
        }
        FlowEngine.userService().deleteByTaskIds(tasks.stream()
            .map(FlowTask::getId)
            .filter(Objects::nonNull)
            .toList());
        List<User> assignees = tasks.stream()
            .<User>map(task -> new FlowUser()
                .setType(TaskAssigneeType.APPROVER.getCode())
                .setProcessedBy(userId)
                .setAssociated(task.getId()))
            .collect(Collectors.toList());
        FlowEngine.userService().saveBatch(assignees);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void backProcess(BackProcessBo bo) {
        FlowTask task = flowTaskMapper.selectById(bo.getTaskId());
        if (task == null) {
            throw new ServiceException("任务不存在！");
        }
        Instance instance = insService.getById(task.getInstanceId());
        if (instance == null) {
            throw new ServiceException("流程实例不存在");
        }
        BusinessStatusEnum.checkBackStatus(instance.getFlowStatus());
        // 退回到申请人节点时流程状态为已退回，否则保持待审核
        String flowStatus = bo.getNodeCode() != null
            && bo.getNodeCode().equals(flwCommonService.applyNodeCode(task.getDefinitionId()))
            ? BusinessStatusEnum.BACK.getStatus() : BusinessStatusEnum.WAITING.getStatus();
        Map<String, Object> variable = new HashMap<>(4);
        variable.put(FlowConstant.MESSAGE_TYPE, bo.getMessageType());
        variable.put(FlowConstant.MESSAGE_NOTICE, bo.getNotice());
        taskService.skip(task.getId(), FlowParams.build()
            .nodeCode(bo.getNodeCode())
            .variable(variable)
            .message(bo.getMessage())
            .skipType("REJECT")
            .flowStatus(flowStatus)
            .hisStatus(TaskStatusEnum.BACK.getStatus())
            .hisTaskExt(bo.getFileId()));
    }

    @Override
    public List<Node> getBackTaskNode(Long taskId, String nowNodeCode) {
        FlowTask task = flowTaskMapper.selectById(taskId);
        if (task == null) {
            throw new ServiceException("任务不存在！");
        }
        checkTaskReadAccess(task);
        List<Node> nowNodes = nodeService.getByNodeCodes(List.of(nowNodeCode), task.getDefinitionId());
        if (nowNodes == null || nowNodes.isEmpty()) {
            return nowNodes == null ? new ArrayList<>() : nowNodes;
        }
        Node nowNode = nowNodes.getFirst();
        if (hasDeputeHandler(taskId)) {
            // 委派中只能退回给委派人（当前节点）
            return nowNodes;
        }
        if (StringUtils.isNotBlank(nowNode.getAnyNodeSkip())) {
            // 节点配置了固定退回节点
            return nodeService.getByNodeCodes(List.of(nowNode.getAnyNodeSkip()), task.getDefinitionId());
        }
        FlowCombine flowCombine = defService.getFlowCombineNoDef(task.getDefinitionId());
        List<Node> previousNodes = previousNodes(nowNode, flowCombine);
        List<HisTask> hisTasks = hisTaskService.getByInsId(task.getInstanceId());
        if (hisTasks == null || hisTasks.isEmpty()) {
            return middleNodes(previousNodes);
        }
        Instance instance = insService.getById(task.getInstanceId());
        if (instance == null) {
            throw new ServiceException("流程实例不存在");
        }
        Set<String> reachable = reachableCodes(instance, flowCombine, nowNode.getNodeCode(),
            task.getDefinitionId());
        List<Node> result = selectBackNodes(hisTasks, middleNodes(previousNodes), reachable);
        if (!result.isEmpty()) {
            // 按办理顺序倒序返回：最近办理过的节点优先退回
            Collections.reverse(result);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void terminationTask(FlowTerminationBo bo) {
        Task task = taskService.getById(bo.getTaskId());
        if (task == null) {
            throw new ServiceException("任务不存在！");
        }
        Instance instance = insService.getById(task.getInstanceId());
        if (instance != null) {
            BusinessStatusEnum.checkInvalidStatus(instance.getFlowStatus());
        }
        // 不忽略办理权限：流程引擎校验当前用户是该任务的办理人
        taskService.termination(bo.getTaskId(), FlowParams.build()
            .message(bo.getComment())
            .flowStatus(BusinessStatusEnum.TERMINATION.getStatus())
            .hisStatus(BusinessStatusEnum.TERMINATION.getStatus()));
    }

    @Override
    public FlowTaskVo selectById(Long taskId) {
        Task task = taskService.getById(taskId);
        if (task == null) {
            return null;
        }
        checkTaskReadAccess(task);
        FlowTaskVo vo = BeanUtil.toBean(task, FlowTaskVo.class);
        Instance instance = insService.getById(task.getInstanceId());
        if (instance == null) {
            throw new ServiceException("流程实例不存在");
        }
        Definition definition = defService.getById(task.getDefinitionId());
        if (definition == null) {
            throw new ServiceException("流程定义不存在");
        }
        vo.setFlowStatus(instance.getFlowStatus());
        vo.setVersion(definition.getVersion());
        vo.setFlowCode(definition.getFlowCode());
        vo.setFlowName(definition.getFlowName());
        vo.setBusinessId(instance.getBusinessId());
        if (StringUtils.isBlank(task.getFormPath())) {
            vo.setFormPath(StringUtils.trimToNull(definition.getFormPath()));
            vo.setFormCustom(definition.getFormCustom());
        }
        FlowNode node = flowNodeMapper.selectOne(Wrappers.lambdaQuery(FlowNode.class)
            .eq(FlowNode::getNodeCode, task.getNodeCode())
            .eq(FlowNode::getDefinitionId, task.getDefinitionId()));
        if (node == null) {
            throw new ServiceException("当前【" + task.getNodeCode() + "】节点编码不存在");
        }
        NodeExtVo nodeExt = flwNodeExtService.parseNodeExt(node.getExt(), instance.getVariableMap());
        vo.setButtonList(nodeExt.getButtonPermissions() == null ? List.of() : nodeExt.getButtonPermissions());
        vo.setCopyList(nodeExt.getCopySettings() == null ? List.of() : nodeExt.getCopySettings().stream()
            .map(Convert::toLong)
            .filter(Objects::nonNull)
            .map(FlowCopyVo::new)
            .toList());
        vo.setVarList(nodeExt.getVariables() == null ? Map.of() : nodeExt.getVariables());
        vo.setNodeRatio(node.getNodeRatio());
        vo.setApplyNode(task.getNodeCode() != null
            && task.getNodeCode().equals(flwCommonService.applyNodeCode(task.getDefinitionId())));
        return vo;
    }

    @Override
    public List<FlowNode> getNextNodeList(FlowNextNodeBo bo) {
        Task task = taskService.getById(bo.getTaskId());
        if (task == null) {
            throw new ServiceException("任务不存在！");
        }
        checkTaskReadAccess(task);
        Instance instance = insService.getById(task.getInstanceId());
        if (instance == null) {
            throw new ServiceException("流程实例不存在");
        }
        Definition definition = defService.getById(task.getDefinitionId());
        if (definition == null) {
            throw new ServiceException("流程定义不存在");
        }
        Map<String, Object> mergedVariable = new LinkedHashMap<>();
        if (instance.getVariableMap() != null) {
            mergedVariable.putAll(instance.getVariableMap());
        }
        mergedVariable.putAll(bo.getVariables());
        List<Node> nextNodes = nodeService.getNextNodeList(task.getDefinitionId(), task.getNodeCode(), null,
            "PASS", mergedVariable);
        if (nextNodes == null || nextNodes.isEmpty()) {
            return new ArrayList<>();
        }
        List<Node> betweenNodes = nextNodes.stream()
            .filter(Objects::nonNull)
            .filter(node -> NodeType.isBetween(node.getNodeType()))
            .toList();
        // 为每个下一节点生成临时任务并解析办理人表达式，再把办理人转换为用户 ID
        List<Task> tempTasks = betweenNodes.stream()
            .map(node -> taskService.addTask(node, instance, definition, FlowParams.build()))
            .collect(Collectors.toList());
        ExpressionUtil.evalVariable(tempTasks, FlowParams.build().variable(mergedVariable));
        List<FlowNode> result = new ArrayList<>(betweenNodes.size());
        for (Node node : betweenNodes) {
            FlowNode flowNode = copyNode(node);
            tempTasks.stream()
                .filter(temp -> temp != null && temp.getNodeCode() != null
                    && temp.getNodeCode().equals(node.getNodeCode()))
                .findFirst()
                .ifPresent(temp -> applyResolvedAssignees(flowNode, temp));
            result.add(flowNode);
        }
        return result;
    }

    @Override
    public FlowHisTask selectHisTaskById(Long taskId) {
        return flowHisTaskMapper.selectOne(Wrappers.lambdaQuery(FlowHisTask.class)
            .eq(FlowHisTask::getId, taskId));
    }

    @Override
    public List<FlowTask> selectByInstId(Long instanceId) {
        return flowTaskMapper.selectList(Wrappers.lambdaQuery(FlowTask.class)
            .eq(FlowTask::getInstanceId, instanceId));
    }

    @Override
    public boolean isTaskEnd(Long instanceId) {
        return !flowTaskMapper.exists(Wrappers.lambdaQuery(FlowTask.class)
            .eq(FlowTask::getInstanceId, instanceId));
    }

    @Override
    public List<RemoteUserVo> currentTaskAllUser(List<Long> taskIds) {
        List<RemoteUserVo> users = selectTaskHandlers(taskIds, true);
        // 办理人的联系方式不对流程参与人开放（催办走完整信息的内部查询）
        return users.stream().map(this::withoutContacts).toList();
    }

    @Override
    public List<RemoteUserVo> selectHandlersByTaskIds(List<Long> taskIds) {
        return selectTaskHandlers(taskIds, false);
    }

    @Override
    public void urgeTask(FlowUrgeTaskBo bo) {
        if (bo.getTaskIdList() == null || bo.getTaskIdList().isEmpty()) {
            throw new ServiceException("请选择要催办的任务");
        }
        List<Task> tasks = bo.getTaskIdList().stream()
            .filter(Objects::nonNull)
            .map(taskService::getById)
            .filter(Objects::nonNull)
            .toList();
        for (Task task : tasks) {
            checkTaskReadAccess(task);
        }
        List<User> handlers = tasks.isEmpty() ? List.of()
            : FlowEngine.userService().getByAssociateds(tasks.stream().map(Task::getId).toList());
        // 邮件通知需要邮箱，催办使用完整信息
        List<RemoteUserVo> receivers = remoteUserService.selectListByIds(handlerIds(handlers));
        if (receivers == null || receivers.isEmpty()) {
            throw new ServiceException("所选任务没有办理人，无法催办");
        }
        flwCommonService.sendMessage(bo.getMessageType(), bo.getMessage(), "单据审批提醒", receivers,
            FlowConstant.PATH_TASK_WAITING);
    }

    /**
     * 校验当前用户能否读取该任务：超级管理员、有任务管理权限的用户，任务的办理人（审批、转办、
     * 委派、抄送）或流程发起人可以；否则拒绝
     */
    private void checkTaskReadAccess(Task task) {
        if (UserContext.isSuperAdmin() || StpUtil.hasPermission("workflow:task:list")
            || StpUtil.hasPermission("workflow:task:edit")) {
            return;
        }
        UserContext.require();
        String userId = UserContext.userIdString();
        List<User> users = FlowEngine.userService().getByAssociateds(List.of(task.getId()));
        if (users != null) {
            for (User user : users) {
                if (user != null && userId != null && userId.equals(user.getProcessedBy())
                    && isAssigneeType(user.getType())) {
                    return;
                }
            }
        }
        Instance instance = insService.getById(task.getInstanceId());
        if (instance != null && userId != null && userId.equals(instance.getCreateBy())) {
            return;
        }
        throw new NotPermissionException("无权访问该流程任务");
    }

    /**
     * 查询这些任务的办理人（flow_user 类型 1 ~ 4），可选校验读取权限；
     * 返回系统模块的用户信息
     */
    private List<RemoteUserVo> selectTaskHandlers(List<Long> taskIds, boolean checkReadAccess) {
        if (taskIds == null || taskIds.isEmpty()) {
            return List.of();
        }
        List<Task> tasks = new ArrayList<>();
        for (Long taskId : taskIds) {
            if (taskId == null) {
                continue;
            }
            Task task = taskService.getById(taskId);
            if (task == null) {
                continue;
            }
            if (checkReadAccess) {
                checkTaskReadAccess(task);
            }
            tasks.add(task);
        }
        if (tasks.isEmpty()) {
            return List.of();
        }
        List<User> handlers = FlowEngine.userService().getByAssociateds(
            tasks.stream().map(Task::getId).toList());
        if (handlers == null || handlers.isEmpty()) {
            return List.of();
        }
        List<RemoteUserVo> users = remoteUserService.selectListByIds(handlerIds(handlers));
        return users == null ? List.of() : users;
    }

    /**
     * 是否办理关系类型（审批、转办、委派、抄送）
     */
    private boolean isAssigneeType(String type) {
        return TaskAssigneeType.APPROVER.getCode().equals(type)
            || TaskAssigneeType.TRANSFER.getCode().equals(type)
            || TaskAssigneeType.DELEGATE.getCode().equals(type)
            || TaskAssigneeType.COPY.getCode().equals(type);
    }

    /**
     * 办理人的用户 ID 集合
     */
    private Set<Long> handlerIds(List<User> handlers) {
        Set<Long> ids = new LinkedHashSet<>();
        if (handlers == null) {
            return ids;
        }
        for (User handler : handlers) {
            if (handler == null) {
                continue;
            }
            Long userId = Convert.toLong(handler.getProcessedBy(), null);
            if (userId != null) {
                ids.add(userId);
            }
        }
        return ids;
    }

    /**
     * 复制用户信息但不带联系方式
     */
    private RemoteUserVo withoutContacts(RemoteUserVo source) {
        RemoteUserVo vo = new RemoteUserVo();
        vo.setUserId(source.getUserId());
        vo.setDeptId(source.getDeptId());
        vo.setUserName(source.getUserName());
        vo.setNickName(source.getNickName());
        vo.setUserType(source.getUserType());
        vo.setGender(source.getGender());
        vo.setStatus(source.getStatus());
        vo.setCreateTime(source.getCreateTime());
        return vo;
    }

    /**
     * 任务是否有委派的办理人（委派中只能退回给委派人）
     */
    private boolean hasDeputeHandler(Long taskId) {
        List<User> deputeUsers = FlowEngine.userService().getByAssociateds(List.of(taskId),
            UserType.DEPUTE.getKey());
        return deputeUsers != null && !deputeUsers.isEmpty();
    }

    /**
     * 按分类查询时取该分类及其下级分类的 ID
     */
    private List<String> categoryIds(FlowTaskBo bo) {
        if (StringUtils.isBlank(bo.getCategory())) {
            return null;
        }
        List<Long> ids = flwCategoryMapper.selectCategoryIdsByParentId(Long.valueOf(bo.getCategory()));
        return ids == null ? null : ids.stream().map(String::valueOf).toList();
    }

    /**
     * 待办列表填写办理人：一次取全部记录的办理人，每条记录的办理人 ID 用逗号连接
     */
    private void fillAssignees(Page<FlowTaskVo> page) {
        if (page == null || page.getRecords() == null || page.getRecords().isEmpty()) {
            return;
        }
        List<Long> taskIds = page.getRecords().stream()
            .map(FlowTaskVo::getId)
            .filter(Objects::nonNull)
            .toList();
        if (taskIds.isEmpty()) {
            return;
        }
        List<User> users = FlowEngine.userService().getByAssociateds(taskIds);
        if (users == null || users.isEmpty()) {
            return;
        }
        Map<Long, StringJoiner> assignees = new HashMap<>();
        for (User user : users) {
            if (user == null || user.getAssociated() == null || StringUtils.isBlank(user.getProcessedBy())) {
                continue;
            }
            assignees.computeIfAbsent(user.getAssociated(), key -> new StringJoiner(","))
                .add(user.getProcessedBy());
        }
        page.getRecords().forEach(record -> {
            StringJoiner joiner = assignees.get(record.getId());
            if (joiner != null && joiner.length() > 0) {
                record.setAssigneeIds(joiner.toString());
            }
        });
    }

    /**
     * 前置节点：从当前节点沿线条反向广度优先遍历到的全部节点（按遍历顺序，不含当前节点）
     */
    private List<Node> previousNodes(Node nowNode, FlowCombine flowCombine) {
        Map<String, Node> nodesByCode = new HashMap<>();
        if (flowCombine.getAllNodes() != null) {
            for (Node node : flowCombine.getAllNodes()) {
                if (node != null && node.getNodeCode() != null) {
                    nodesByCode.putIfAbsent(node.getNodeCode(), node);
                }
            }
        }
        Map<String, List<String>> incoming = new HashMap<>();
        if (flowCombine.getAllSkips() != null) {
            for (Skip skip : flowCombine.getAllSkips()) {
                if (skip == null || skip.getNowNodeCode() == null || skip.getNextNodeCode() == null) {
                    continue;
                }
                incoming.computeIfAbsent(skip.getNextNodeCode(), key -> new ArrayList<>()).add(skip.getNowNodeCode());
            }
        }
        List<Node> result = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        visited.add(nowNode.getNodeCode());
        Deque<String> queue = new ArrayDeque<>();
        queue.add(nowNode.getNodeCode());
        while (!queue.isEmpty()) {
            String nodeCode = queue.poll();
            for (String prevCode : incoming.getOrDefault(nodeCode, List.of())) {
                if (!visited.add(prevCode)) {
                    continue;
                }
                Node prev = nodesByCode.get(prevCode);
                if (prev != null) {
                    result.add(prev);
                    queue.add(prevCode);
                }
            }
        }
        return result;
    }

    /**
     * 中间节点（可办理业务的节点）
     */
    private List<Node> middleNodes(List<Node> nodes) {
        return nodes.stream()
            .filter(Objects::nonNull)
            .filter(node -> NodeType.isBetween(node.getNodeType()))
            .collect(Collectors.toCollection(ArrayList::new));
    }

    /**
     * 从开始节点沿通过方向可达的节点编码；条件变量缺失的分支跳过；
     * 当前节点不可达（分支条件不完整导致无法判断）时返回 null，表示不按可达性过滤
     */
    private Set<String> reachableCodes(Instance instance, FlowCombine flowCombine, String nowNodeCode,
                                       Long definitionId) {
        Node startNode = nodeService.getStartNode(definitionId);
        if (startNode == null) {
            return null;
        }
        Set<String> visited = new LinkedHashSet<>();
        visited.add(startNode.getNodeCode());
        List<Node> frontier = new ArrayList<>(List.of(startNode));
        Map<String, Object> variable = instance.getVariableMap();
        while (!frontier.isEmpty()) {
            List<Node> nextFrontier = new ArrayList<>();
            for (Node node : frontier) {
                try {
                    List<Node> successors = nodeService.getNextNodeList(node, null, "PASS", variable, null,
                        flowCombine);
                    if (successors == null) {
                        continue;
                    }
                    for (Node successor : successors) {
                        if (successor != null && successor.getNodeCode() != null
                            && visited.add(successor.getNodeCode())) {
                            nextFrontier.add(successor);
                        }
                    }
                } catch (FlowException e) {
                    if (isMissingCondition(e)) {
                        continue;
                    }
                    throw e;
                }
            }
            frontier = nextFrontier;
        }
        return visited.contains(nowNodeCode) ? visited : null;
    }

    /**
     * 引擎因条件变量缺失而无法判断走向时跳过该分支
     */
    private boolean isMissingCondition(FlowException e) {
        String message = e.getMessage();
        return message != null && (message.contains(ExceptionCons.NULL_CONDITION_VALUE)
            || message.contains(ExceptionCons.NULL_SKIP_TYPE));
    }

    /**
     * 按历史任务的顺序取可退回的节点：前置节点中是中间节点、可达（需要过滤时）且未加入过的
     */
    private List<Node> selectBackNodes(List<HisTask> hisTasks, List<Node> candidates, Set<String> reachable) {
        List<Node> selected = new ArrayList<>();
        Set<String> selectedCodes = new HashSet<>();
        for (HisTask hisTask : hisTasks) {
            for (Node candidate : candidates) {
                if (candidate.getNodeCode() != null && candidate.getNodeCode().equals(hisTask.getTargetNodeCode())
                    && (reachable == null || reachable.contains(candidate.getNodeCode()))
                    && selectedCodes.add(candidate.getNodeCode())) {
                    selected.add(candidate);
                    break;
                }
            }
        }
        return selected;
    }

    /**
     * 临时任务解析出的办理人转换为用户 ID，填充到节点的办理人标识
     */
    private void applyResolvedAssignees(FlowNode flowNode, Task tempTask) {
        if (tempTask.getPermissionList() == null || tempTask.getPermissionList().isEmpty()) {
            return;
        }
        List<RemoteUserVo> users = flwTaskAssigneeService.fetchUsersByStorageIds(
            String.join(",", tempTask.getPermissionList()));
        if (users == null || users.isEmpty()) {
            return;
        }
        flowNode.setPermissionFlag(users.stream()
            .map(user -> String.valueOf(user.getUserId()))
            .collect(Collectors.joining(",")));
    }

    /**
     * 按同名属性复制为流程节点实体
     */
    private FlowNode copyNode(Node source) {
        FlowNode target = new FlowNode();
        target.setTenantId(source.getTenantId());
        target.setDelFlag(source.getDelFlag());
        target.setNodeType(source.getNodeType());
        target.setDefinitionId(source.getDefinitionId());
        target.setNodeCode(source.getNodeCode());
        target.setNodeName(source.getNodeName());
        target.setNodeRatio(source.getNodeRatio());
        target.setPermissionFlag(source.getPermissionFlag());
        target.setCoordinate(source.getCoordinate());
        target.setVersion(source.getVersion());
        target.setAnyNodeSkip(source.getAnyNodeSkip());
        target.setListenerType(source.getListenerType());
        target.setListenerPath(source.getListenerPath());
        target.setFormCustom(source.getFormCustom());
        target.setFormPath(source.getFormPath());
        target.setExt(source.getExt());
        return target;
    }
}
