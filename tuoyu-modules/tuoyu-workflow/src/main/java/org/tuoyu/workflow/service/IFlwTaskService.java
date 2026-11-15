package org.tuoyu.workflow.service;

import org.dromara.warm.flow.core.entity.Node;
import org.dromara.warm.flow.core.entity.Task;
import org.dromara.warm.flow.orm.entity.FlowHisTask;
import org.dromara.warm.flow.orm.entity.FlowNode;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.tuoyu.common.core.domain.PageResult;
import org.tuoyu.common.mybatis.core.page.PageParam;
import org.tuoyu.system.api.domain.vo.RemoteUserVo;
import org.tuoyu.workflow.api.domain.RemoteStartProcessReturn;
import org.tuoyu.workflow.domain.bo.BackProcessBo;
import org.tuoyu.workflow.domain.bo.CompleteTaskBo;
import org.tuoyu.workflow.domain.bo.FlowCopyBo;
import org.tuoyu.workflow.domain.bo.FlowNextNodeBo;
import org.tuoyu.workflow.domain.bo.FlowTaskBo;
import org.tuoyu.workflow.domain.bo.FlowTerminationBo;
import org.tuoyu.workflow.domain.bo.FlowUrgeTaskBo;
import org.tuoyu.workflow.domain.bo.StartProcessBo;
import org.tuoyu.workflow.domain.bo.TaskOperationBo;
import org.tuoyu.workflow.domain.vo.FlowHisTaskVo;
import org.tuoyu.workflow.domain.vo.FlowTaskVo;

import java.util.List;

/**
 * 流程任务 服务层：启动、办理、退回、终止与任务操作，我的与全部的待办 / 已办 / 抄送查询
 *
 * @author tuoyu
 */
public interface IFlwTaskService {

    /**
     * 启动流程：同一业务 ID 已有实例（退回、撤销等）时复用并续提交
     *
     * @param startProcessBo 启动参数
     * @return 实例 ID 与申请人任务 ID
     */
    RemoteStartProcessReturn startWorkFlow(StartProcessBo startProcessBo);

    /**
     * 办理任务
     *
     * @param completeTaskBo 办理参数
     */
    void completeTask(CompleteTaskBo completeTaskBo);

    /**
     * 任务运行时操作（委派、转办、加签、减签）
     *
     * @param bo             操作参数
     * @param taskOperation  操作类型编码
     */
    void taskOperation(TaskOperationBo bo, String taskOperation);

    /**
     * 登记本次办理的抄送：生成一条早于办理记录的抄送历史并通知抄送人
     *
     * @param task         办理的任务
     * @param flowCopyList 抄送名单
     */
    void setCopy(Task task, List<FlowCopyBo> flowCopyList);

    /**
     * 当前用户的待办任务分页
     *
     * @param bo        查询条件
     * @param pageParam 分页
     * @return 待办任务
     */
    PageResult<FlowTaskVo> pageByTaskWait(FlowTaskBo bo, PageParam pageParam);

    /**
     * 全部待办任务分页（流程监控）
     *
     * @param bo        查询条件
     * @param pageParam 分页
     * @return 待办任务
     */
    PageResult<FlowTaskVo> pageByAllTaskWait(FlowTaskBo bo, PageParam pageParam);

    /**
     * 当前用户的已办任务分页
     *
     * @param bo        查询条件
     * @param pageParam 分页
     * @return 已办任务
     */
    PageResult<FlowHisTaskVo> pageByTaskFinish(FlowTaskBo bo, PageParam pageParam);

    /**
     * 全部已办任务分页（流程监控）
     *
     * @param bo        查询条件
     * @param pageParam 分页
     * @return 已办任务
     */
    PageResult<FlowHisTaskVo> pageByAllTaskFinish(FlowTaskBo bo, PageParam pageParam);

    /**
     * 当前用户的抄送分页
     *
     * @param bo        查询条件
     * @param pageParam 分页
     * @return 抄送任务
     */
    PageResult<FlowTaskVo> pageByTaskCopy(FlowTaskBo bo, PageParam pageParam);

    /**
     * 修改任务办理人：替换这些任务的办理人为指定用户（审批人类型）
     *
     * @param taskIdList 任务 ID
     * @param userId     办理人用户 ID
     */
    void updateAssignee(List<Long> taskIdList, String userId);

    /**
     * 退回：驳回到指定节点，退回到申请人节点时流程状态为已退回
     *
     * @param bo 退回参数
     */
    void backProcess(BackProcessBo bo);

    /**
     * 可退回的节点：固定退回节点、前置节点（按历史任务可达性过滤）
     *
     * @param taskId      任务 ID
     * @param nowNodeCode 当前节点编码
     * @return 可退回的节点
     */
    List<Node> getBackTaskNode(Long taskId, String nowNodeCode);

    /**
     * 终止流程：以终止状态结束实例（校验办理权限）
     *
     * @param bo 终止参数
     */
    void terminationTask(FlowTerminationBo bo);

    /**
     * 查询任务：带流程信息、按钮权限、抄送对象、自定义参数与是否申请人节点
     *
     * @param taskId 任务 ID
     * @return 任务视图；任务不存在时为 null
     */
    FlowTaskVo selectById(Long taskId);

    /**
     * 当前任务的下一节点（中间节点），解析出的办理人转换为用户 ID
     *
     * @param bo 查询参数
     * @return 下一节点
     */
    List<FlowNode> getNextNodeList(FlowNextNodeBo bo);

    /**
     * 按 ID 查询历史任务
     *
     * @param taskId 任务 ID
     * @return 历史任务
     */
    FlowHisTask selectHisTaskById(Long taskId);

    /**
     * 按实例查询运行中的任务
     *
     * @param instanceId 实例 ID
     * @return 任务列表
     */
    List<FlowTask> selectByInstId(Long instanceId);

    /**
     * 实例下是否没有运行中的任务（流程是否结束）
     *
     * @param instanceId 实例 ID
     * @return true 已结束
     */
    boolean isTaskEnd(Long instanceId);

    /**
     * 这些任务的办理人（对流程参与人开放，不带邮箱、手机号）
     *
     * @param taskIds 任务 ID
     * @return 办理人
     */
    List<RemoteUserVo> currentTaskAllUser(List<Long> taskIds);

    /**
     * 这些任务的办理人（流程内部通知使用，完整信息，不校验读取权限）
     *
     * @param taskIds 任务 ID
     * @return 办理人
     */
    List<RemoteUserVo> selectHandlersByTaskIds(List<Long> taskIds);

    /**
     * 催办：通知所选任务的办理人尽快处理
     *
     * @param bo 催办参数
     */
    void urgeTask(FlowUrgeTaskBo bo);

}
