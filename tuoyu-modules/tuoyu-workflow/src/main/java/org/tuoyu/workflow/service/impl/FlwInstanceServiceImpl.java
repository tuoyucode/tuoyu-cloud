package org.tuoyu.workflow.service.impl;

import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.warm.flow.core.FlowEngine;
import org.dromara.warm.flow.core.constant.ExceptionCons;
import org.dromara.warm.flow.core.dto.FlowParams;
import org.dromara.warm.flow.core.entity.Definition;
import org.dromara.warm.flow.core.entity.Instance;
import org.dromara.warm.flow.core.entity.User;
import org.dromara.warm.flow.core.enums.NodeType;
import org.dromara.warm.flow.core.service.DefService;
import org.dromara.warm.flow.core.service.InsService;
import org.dromara.warm.flow.core.service.TaskService;
import org.dromara.warm.flow.orm.entity.FlowDefinition;
import org.dromara.warm.flow.orm.entity.FlowHisTask;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.dromara.warm.flow.orm.mapper.FlowHisTaskMapper;
import org.dromara.warm.flow.orm.mapper.FlowInstanceMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.tuoyu.common.core.context.UserContext;
import org.tuoyu.common.core.domain.PageResult;
import org.tuoyu.common.core.enums.BusinessStatusEnum;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.core.utils.StringUtils;
import org.tuoyu.common.liteflow.utils.LiteFlowUtils;
import org.tuoyu.common.mybatis.core.page.PageParam;
import org.tuoyu.common.mybatis.core.page.PageResults;
import org.tuoyu.common.mybatis.core.query.LambdaJoinQueryBuilder;
import org.tuoyu.common.mybatis.core.query.QueryBuilder;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.enums.TaskAssigneeType;
import org.tuoyu.workflow.domain.FlowInstanceBizExt;
import org.tuoyu.workflow.domain.bo.FlowCancelBo;
import org.tuoyu.workflow.domain.bo.FlowInstanceBo;
import org.tuoyu.workflow.domain.bo.FlowInvalidBo;
import org.tuoyu.workflow.domain.bo.FlowVariableBo;
import org.tuoyu.workflow.domain.context.InstanceDeleteContext;
import org.tuoyu.workflow.domain.vo.FlowHisTaskVo;
import org.tuoyu.workflow.domain.vo.FlowInstanceVo;
import org.tuoyu.workflow.mapper.FlwCategoryMapper;
import org.tuoyu.workflow.mapper.FlwInstanceMapper;
import org.tuoyu.workflow.service.IFlwInstanceService;
import org.tuoyu.workflow.service.IFlwTaskService;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 流程实例服务：查询按运行中、已结束与发起人区分；读取范围（审批记录、流程图）只对流程参与人、
 * 流程管理员开放；删除经 LiteFlow 链路执行（权限校验、删除事件、执行删除）；
 * 撤销与作废把流程推进到对应状态并结束全部任务
 *
 * @author tuoyu
 */
@Slf4j
@RequiredArgsConstructor
@Service
@ConditionalOnEnable
public class FlwInstanceServiceImpl implements IFlwInstanceService {

    private static final String DELETE_CHAIN = "deleteInstanceChain";

    private final InsService insService;

    private final DefService defService;

    private final TaskService taskService;

    private final FlowHisTaskMapper flowHisTaskMapper;

    private final FlowInstanceMapper flowInstanceMapper;

    private final IFlwTaskService flwTaskService;

    private final FlwInstanceMapper flwInstanceMapper;

    private final FlwCategoryMapper flwCategoryMapper;

    @Override
    public PageResult<FlowInstanceVo> selectRunningInstanceList(FlowInstanceBo bo, PageParam pageParam) {
        return selectInstancePage(bo, pageParam, BusinessStatusEnum.runningStatus(), null);
    }

    @Override
    public PageResult<FlowInstanceVo> selectFinishInstanceList(FlowInstanceBo bo, PageParam pageParam) {
        return selectInstancePage(bo, pageParam, BusinessStatusEnum.finishStatus(), null);
    }

    @Override
    public PageResult<FlowInstanceVo> selectCurrentInstanceList(FlowInstanceBo bo, PageParam pageParam) {
        String userId = UserContext.require().getUserId().toString();
        return selectInstancePage(bo, pageParam, BusinessStatusEnum.runningStatus(), userId);
    }

    @Override
    public FlowInstanceVo queryByBusinessId(String businessId) {
        FlowInstance instance = selectInstByBusinessId(businessId);
        if (instance == null) {
            throw new ServiceException(ExceptionCons.NOT_FOUNT_INSTANCE);
        }
        FlowInstanceVo vo = BeanUtil.toBean(instance, FlowInstanceVo.class);
        Definition definition = defService.getById(instance.getDefinitionId());
        if (definition == null) {
            throw new ServiceException(ExceptionCons.NOT_FOUNT_DEF);
        }
        vo.setFlowName(definition.getFlowName());
        vo.setFlowCode(definition.getFlowCode());
        vo.setVersion(definition.getVersion());
        vo.setFormCustom(definition.getFormCustom());
        vo.setFormPath(definition.getFormPath());
        vo.setCategory(definition.getCategory());
        return vo;
    }

    @Override
    public FlowInstance selectInstByBusinessId(String businessId) {
        return flowInstanceMapper.selectOne(Wrappers.lambdaQuery(FlowInstance.class)
            .eq(FlowInstance::getBusinessId, businessId));
    }

    @Override
    public FlowInstance selectInstById(Long instanceId) {
        return flowInstanceMapper.selectById(instanceId);
    }

    @Override
    public List<FlowInstance> selectInstListByIdList(List<Long> instanceIds) {
        return flowInstanceMapper.selectByIds(instanceIds);
    }

    @Override
    public FlowInstance selectByTaskId(Long taskId) {
        // 运行中的任务存在时取它的实例，否则按历史任务取（协办产生的历史记录沿用原任务 ID）
        org.dromara.warm.flow.core.entity.Task task = taskService.getById(taskId);
        if (task != null) {
            return flowInstanceMapper.selectById(task.getInstanceId());
        }
        FlowHisTask hisTask = flwTaskService.selectHisTaskById(taskId);
        return hisTask == null ? null : flowInstanceMapper.selectById(hisTask.getInstanceId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteByBusinessIds(List<String> businessIds) {
        InstanceDeleteContext context = InstanceDeleteContext.byBusinessIds(businessIds);
        LiteFlowUtils.execute(DELETE_CHAIN, context);
        return context.isResult();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteByInstanceIds(List<Long> instanceIds) {
        InstanceDeleteContext context = InstanceDeleteContext.byInstanceIds(instanceIds);
        LiteFlowUtils.execute(DELETE_CHAIN, context);
        checkDeleteResult(context);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteHisByInstanceIds(List<Long> instanceIds) {
        InstanceDeleteContext context = InstanceDeleteContext.byHistoryInstanceIds(instanceIds);
        LiteFlowUtils.execute(DELETE_CHAIN, context);
        checkDeleteResult(context);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelProcessApply(FlowCancelBo bo) {
        FlowInstance instance = selectInstByBusinessId(bo.getBusinessId());
        if (instance == null) {
            throw new ServiceException(ExceptionCons.NOT_FOUNT_INSTANCE);
        }
        Definition definition = defService.getById(instance.getDefinitionId());
        if (definition == null) {
            throw new ServiceException(ExceptionCons.NOT_FOUNT_DEF);
        }
        String userId = UserContext.userIdString();
        if (!UserContext.isSuperAdmin() && (instance.getCreateBy() == null || !instance.getCreateBy().equals(userId))) {
            throw new ServiceException("权限不足，无法撤销流程!");
        }
        BusinessStatusEnum.checkCancelStatus(instance.getFlowStatus());
        taskService.revoke(instance.getId(), FlowParams.build()
            .message(bo.getMessage())
            .flowStatus(BusinessStatusEnum.CANCEL.getStatus())
            .hisStatus(BusinessStatusEnum.CANCEL.getStatus())
            .handler(userId)
            .ignore(true));
    }

    @Override
    public Map<String, Object> flowHisTaskList(String businessId) {
        FlowInstance instance = selectInstByBusinessId(businessId);
        if (instance == null) {
            throw new ServiceException(ExceptionCons.NOT_FOUNT_INSTANCE);
        }
        checkReadAccess(instance);
        Map<String, Object> result = new HashMap<>(4);
        result.put("list", hisTaskList(instance));
        result.put("instanceId", instance.getId());
        return result;
    }

    @Override
    public void checkInstanceReadAccess(Long instanceId) {
        FlowInstance instance = flowInstanceMapper.selectById(instanceId);
        if (instance == null) {
            throw new ServiceException(ExceptionCons.NOT_FOUNT_INSTANCE);
        }
        checkReadAccess(instance);
    }

    @Override
    public void updateStatus(Long instanceId, String status) {
        flowInstanceMapper.update(Wrappers.lambdaUpdate(FlowInstance.class)
            .set(FlowInstance::getFlowStatus, status)
            .eq(FlowInstance::getId, instanceId));
    }

    @Override
    public Map<String, Object> instanceVariable(Long instanceId) {
        FlowInstance instance = flowInstanceMapper.selectById(instanceId);
        if (instance == null) {
            throw new ServiceException(ExceptionCons.NOT_FOUNT_INSTANCE);
        }
        List<Map<String, Object>> variableList = new ArrayList<>();
        if (StringUtils.isNotBlank(instance.getVariable())) {
            FlowEngine.jsonConvert.strToMap(instance.getVariable()).forEach((key, value) -> {
                Map<String, Object> item = new HashMap<>(4);
                item.put("key", key);
                item.put("value", value);
                variableList.add(item);
            });
        }
        Map<String, Object> result = new HashMap<>(4);
        result.put("variableList", variableList);
        result.put("variable", instance.getVariable());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateVariable(FlowVariableBo bo) {
        FlowInstance instance = flowInstanceMapper.selectById(bo.getInstanceId());
        if (instance == null) {
            throw new ServiceException(ExceptionCons.NOT_FOUNT_INSTANCE);
        }
        Map<String, Object> variables = new LinkedHashMap<>();
        if (StringUtils.isNotBlank(instance.getVariable())) {
            variables.putAll(FlowEngine.jsonConvert.strToMap(instance.getVariable()));
        }
        String key = bo.getKey();
        if (!variables.containsKey(key)) {
            throw new ServiceException("流程变量 " + key + " 不存在，只能修改已有的变量");
        }
        variables.put(key, convertVariable(key, variables.get(key), bo.getValue()));
        instance.setVariable(FlowEngine.jsonConvert.objToStr(variables));
        if (flowInstanceMapper.updateById(instance) == 0) {
            throw new ServiceException(ExceptionCons.NOT_FOUNT_INSTANCE);
        }
    }

    @Override
    public void setVariable(Long instanceId, Map<String, Object> variable) {
        Instance instance = insService.getById(instanceId);
        if (instance == null) {
            return;
        }
        taskService.mergeVariable(instance, variable);
        insService.updateById(instance);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void processInvalid(FlowInvalidBo bo) {
        Instance instance = insService.getById(bo.getId());
        if (instance != null) {
            BusinessStatusEnum.checkInvalidStatus(instance.getFlowStatus());
        }
        taskService.terminationByInsId(bo.getId(), FlowParams.build()
            .message(bo.getComment())
            .flowStatus(BusinessStatusEnum.INVALID.getStatus())
            .hisStatus(BusinessStatusEnum.INVALID.getStatus())
            .ignore(true));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void active(Long instanceId, boolean active) {
        boolean updated = active ? insService.active(instanceId) : insService.unActive(instanceId);
        if (!updated) {
            throw new ServiceException((active ? "激活" : "挂起") + "流程实例失败，实例未更新");
        }
    }

    /**
     * 联表分页查询流程实例（关联流程定义与业务扩展）；{@code createBy} 非空白时只查该用户发起的实例
     */
    private PageResult<FlowInstanceVo> selectInstancePage(FlowInstanceBo bo, PageParam pageParam,
                                                          List<String> statuses, String createBy) {
        LambdaJoinQueryBuilder<FlowInstance> query = QueryBuilder.lambdaJoin("fi", FlowInstance.class)
            .select("fi", FlowInstance::getId, FlowInstance::getCreateTime, FlowInstance::getUpdateTime,
                FlowInstance::getDelFlag, FlowInstance::getDefinitionId, FlowInstance::getBusinessId,
                FlowInstance::getNodeType, FlowInstance::getNodeCode, FlowInstance::getNodeName,
                FlowInstance::getVariable, FlowInstance::getFlowStatus, FlowInstance::getActivityStatus,
                FlowInstance::getCreateBy, FlowInstance::getExt)
            .select("fd", FlowDefinition::getFlowName, FlowDefinition::getFlowCode, FlowDefinition::getVersion,
                FlowDefinition::getFormCustom, FlowDefinition::getFormPath, FlowDefinition::getCategory)
            .select("biz", FlowInstanceBizExt::getBusinessCode, FlowInstanceBizExt::getBusinessTitle)
            .leftJoin(FlowDefinition.class, "fd", FlowDefinition::getId, FlowInstance::getDefinitionId)
            .leftJoin(FlowInstanceBizExt.class, "biz", FlowInstanceBizExt::getInstanceId, FlowInstance::getId)
            .likeIfText("fi", FlowInstance::getNodeName, bo.getNodeName())
            .likeIfText("fd", FlowDefinition::getFlowName, bo.getFlowName())
            .likeIfText("fd", FlowDefinition::getFlowCode, bo.getFlowCode())
            .inIfNotEmpty("fd", FlowDefinition::getCategory, categoryIds(bo))
            .eqIfText("fi", FlowInstance::getBusinessId, bo.getBusinessId())
            .inIfNotEmpty("fi", FlowInstance::getCreateBy, bo.getCreateByIds())
            .eqIfText("fi", FlowInstance::getCreateBy, createBy)
            .in("fi", FlowInstance::getFlowStatus, statuses)
            .orderByDesc("fi", FlowInstance::getCreateTime);
        Page<FlowInstanceVo> page = flwInstanceMapper.selectInstanceList(
            pageParam.toPage(FlowInstance.class, "fi"), query.build());
        return PageResults.of(page);
    }

    /**
     * 按分类筛选时把子分类一并纳入
     */
    private List<String> categoryIds(FlowInstanceBo bo) {
        if (StringUtils.isBlank(bo.getCategory())) {
            return null;
        }
        return flwCategoryMapper.selectCategoryIdsByParentId(Long.valueOf(bo.getCategory())).stream()
            .map(String::valueOf)
            .toList();
    }

    /**
     * 校验当前用户能否查看该实例：流程管理员（超级管理员或有人流程实例或任务管理权限的人）、发起人、
     * 办理过任务的人、当前任务或历史任务的办理关系人（审批人、转办、委派、抄送）可以查看
     */
    private void checkReadAccess(FlowInstance instance) {
        if (UserContext.isSuperAdmin() || StpUtil.hasPermissionOr("workflow:instance:query",
            "workflow:instance:list", "workflow:task:list", "workflow:task:edit")) {
            return;
        }
        String userId = UserContext.require().getUserId().toString();
        if (userId.equals(instance.getCreateBy())) {
            return;
        }
        List<Long> hisTaskIds = new ArrayList<>();
        for (FlowHisTask hisTask : hisTasks(instance.getId())) {
            if (hisTask.getTaskId() != null) {
                hisTaskIds.add(hisTask.getTaskId());
            }
            if (userId.equals(hisTask.getApprover())) {
                return;
            }
        }
        List<Long> taskIds = new ArrayList<>(currentTaskIds(instance.getId()));
        taskIds.addAll(hisTaskIds);
        if (!taskIds.isEmpty()) {
            List<User> users = FlowEngine.userService().getByAssociateds(taskIds);
            if (users != null) {
                for (User user : users) {
                    if (user != null && userId.equals(user.getProcessedBy()) && isAssigneeType(user.getType())) {
                        return;
                    }
                }
            }
        }
        throw new NotPermissionException("无权查看该流程");
    }

    /**
     * 实例的历史任务（只取办理人与任务 ID）
     */
    private List<FlowHisTask> hisTasks(Long instanceId) {
        List<FlowHisTask> hisTasks = flowHisTaskMapper.selectList(Wrappers.lambdaQuery(FlowHisTask.class)
            .select(FlowHisTask::getTaskId, FlowHisTask::getApprover)
            .eq(FlowHisTask::getInstanceId, instanceId));
        return hisTasks == null ? List.of() : hisTasks;
    }

    private List<Long> currentTaskIds(Long instanceId) {
        List<FlowTask> tasks = flwTaskService.selectByInstId(instanceId);
        if (tasks == null) {
            return List.of();
        }
        return tasks.stream().map(FlowTask::getId).filter(Objects::nonNull).toList();
    }

    /**
     * 流程记录：运行中的任务在前（状态待审核、办理人为当前关联用户），中间节点的历史任务在后（按更新时间降序）
     */
    private List<FlowHisTaskVo> hisTaskList(FlowInstance instance) {
        List<FlowTask> currentTasks = flwTaskService.selectByInstId(instance.getId());
        List<FlowHisTaskVo> list = new ArrayList<>();
        if (currentTasks != null && !currentTasks.isEmpty()) {
            Map<Long, String> approvers = taskApprovers(currentTasks);
            for (FlowTask task : currentTasks) {
                FlowHisTaskVo vo = BeanUtil.toBean(task, FlowHisTaskVo.class);
                vo.setFlowStatus(BusinessStatusEnum.WAITING.getStatus());
                vo.setUpdateTime(null);
                vo.setRunDuration(null);
                vo.setApprover(approvers.get(task.getId()));
                list.add(vo);
            }
        }
        List<FlowHisTask> hisTasks = flowHisTaskMapper.selectList(Wrappers.lambdaQuery(FlowHisTask.class)
            .eq(FlowHisTask::getInstanceId, instance.getId())
            .eq(FlowHisTask::getNodeType, NodeType.BETWEEN.getKey())
            .orderByDesc(FlowHisTask::getUpdateTime));
        if (hisTasks != null) {
            for (FlowHisTask hisTask : hisTasks) {
                list.add(BeanUtil.toBean(hisTask, FlowHisTaskVo.class));
            }
        }
        return list;
    }

    /**
     * 每个运行中任务的办理人（流程用户的 processedBy，逗号连接）
     */
    private Map<Long, String> taskApprovers(List<FlowTask> tasks) {
        List<Long> taskIds = tasks.stream().map(FlowTask::getId).filter(Objects::nonNull).toList();
        Map<Long, List<String>> byTask = new HashMap<>();
        if (!taskIds.isEmpty()) {
            List<User> users = FlowEngine.userService().getByAssociateds(taskIds);
            if (users != null) {
                for (User user : users) {
                    if (user == null || user.getAssociated() == null || StringUtils.isBlank(user.getProcessedBy())) {
                        continue;
                    }
                    byTask.computeIfAbsent(user.getAssociated(), key -> new ArrayList<>()).add(user.getProcessedBy());
                }
            }
        }
        Map<Long, String> approvers = new HashMap<>();
        byTask.forEach((taskId, processedByList) -> approvers.put(taskId, String.join(",", processedByList)));
        return approvers;
    }

    /**
     * 按变量原来的类型转换新值（接口传入的都是字符串，原样保存会把数字、布尔变量变成字符串，
     * 条件表达式比较时出错）；无法转换、不是简单的值时拒绝
     */
    private Object convertVariable(String key, Object original, String rawValue) {
        if (original instanceof Map || original instanceof Collection) {
            throw new ServiceException("流程变量 " + key + " 不是简单的值，不能在这里修改");
        }
        String trimmed = rawValue == null ? null : rawValue.trim();
        if (original instanceof Boolean) {
            if ("true".equalsIgnoreCase(trimmed)) {
                return Boolean.TRUE;
            }
            if ("false".equalsIgnoreCase(trimmed)) {
                return Boolean.FALSE;
            }
            throw unconvertible(key, original, rawValue);
        }
        try {
            if (original instanceof Integer) {
                return Integer.valueOf(trimmed);
            }
            if (original instanceof Long || original instanceof Short || original instanceof Byte) {
                return Long.valueOf(trimmed);
            }
            if (original instanceof Number) {
                return new BigDecimal(trimmed);
            }
        } catch (NumberFormatException e) {
            throw unconvertible(key, original, rawValue);
        }
        return rawValue;
    }

    private ServiceException unconvertible(String key, Object original, String rawValue) {
        return new ServiceException("流程变量 " + key + " 的类型为 " + original.getClass().getSimpleName()
            + "，新值 " + rawValue + " 无法转换");
    }

    /**
     * 删除结果：没有加载到实例说明实例不存在；加载到但引擎没有删除说明删除失败
     */
    private void checkDeleteResult(InstanceDeleteContext context) {
        if (context.isResult()) {
            return;
        }
        if (context.getFlowInstances() == null || context.getFlowInstances().isEmpty()) {
            throw new ServiceException(ExceptionCons.NOT_FOUNT_INSTANCE);
        }
        throw new ServiceException("删除流程实例失败");
    }

    private boolean isAssigneeType(String type) {
        return TaskAssigneeType.APPROVER.getCode().equals(type)
            || TaskAssigneeType.TRANSFER.getCode().equals(type)
            || TaskAssigneeType.DELEGATE.getCode().equals(type)
            || TaskAssigneeType.COPY.getCode().equals(type);
    }

}
