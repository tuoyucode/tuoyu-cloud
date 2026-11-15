package org.tuoyu.workflow.service;

import org.tuoyu.workflow.api.domain.RemoteCompleteTask;
import org.tuoyu.workflow.api.domain.RemoteStartProcess;
import org.tuoyu.workflow.api.domain.RemoteStartProcessReturn;

import java.util.List;
import java.util.Map;

/**
 * 通用工作流服务：业务模块（跨服务经 {@code RemoteWorkflowService}，单体中本地调用）发起、办理、查询审批流程。
 * 方法与 {@link org.tuoyu.workflow.api.RemoteWorkflowService} 一一对应
 *
 * @author tuoyu
 */
public interface WorkflowService {

    /**
     * 删除业务数据对应的流程实例；业务没有对应的流程实例不算失败
     *
     * @param businessIds 业务 ID
     * @return 是否删除了流程实例
     */
    boolean deleteInstance(List<String> businessIds);

    /**
     * 按任务 ID 查询单据的流程状态
     *
     * @param taskId 任务 ID
     * @return 流程状态；任务或其实例不存在时为空字符串
     */
    String getBusinessStatusByTaskId(Long taskId);

    /**
     * 按业务 ID 查询单据的流程状态
     *
     * @param businessId 业务 ID
     * @return 流程状态；没有对应的流程实例时为空字符串
     */
    String getBusinessStatus(String businessId);

    /**
     * 设置流程实例的变量：合并到实例已有变量后保存
     *
     * @param instanceId 流程实例 ID
     * @param variable   流程变量
     */
    void setVariable(Long instanceId, Map<String, Object> variable);

    /**
     * 读取流程实例的变量
     *
     * @param instanceId 流程实例 ID
     * @return {@code variableList}（键值列表）与 {@code variable}（变量 JSON 原文）
     */
    Map<String, Object> instanceVariable(Long instanceId);

    /**
     * 按业务 ID 查询流程实例 ID
     *
     * @param businessId 业务 ID
     * @return 流程实例 ID；没有对应的流程实例时为 null
     */
    Long getInstanceIdByBusinessId(String businessId);

    /**
     * 校验当前用户能否查看该流程：没有对应的流程实例时抛 404、无权查看时抛 403 的业务异常
     *
     * @param businessId 业务 ID
     */
    void checkReadAccess(String businessId);

    /**
     * 启动流程
     *
     * @param startProcess 启动参数
     * @return 流程实例 ID 与申请人任务 ID
     */
    RemoteStartProcessReturn startWorkFlow(RemoteStartProcess startProcess);

    /**
     * 办理任务：变量原样传递，调用方可以设置 ignore 等内部变量（后台办理没有用户信息）
     *
     * @param completeTask 办理参数
     */
    void completeTask(RemoteCompleteTask completeTask);

    /**
     * 办理任务（后台办理）：忽略办理权限校验
     *
     * @param taskId  任务 ID
     * @param message 办理意见
     */
    void completeTask(Long taskId, String message);

    /**
     * 启动流程并办理申请人任务：启动与办理在同一个事务中，办理失败时启动一起回滚
     *
     * @param startProcess 启动参数
     */
    void startCompleteTask(RemoteStartProcess startProcess);

}
