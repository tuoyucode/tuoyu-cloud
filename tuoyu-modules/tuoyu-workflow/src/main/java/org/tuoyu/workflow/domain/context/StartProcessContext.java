package org.tuoyu.workflow.domain.context;

import lombok.Data;
import org.dromara.warm.flow.core.entity.Definition;
import org.dromara.warm.flow.core.entity.Instance;
import org.dromara.warm.flow.core.entity.Task;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.tuoyu.workflow.api.domain.RemoteStartProcessReturn;
import org.tuoyu.workflow.domain.FlowInstanceBizExt;
import org.tuoyu.workflow.domain.bo.StartProcessBo;

import java.util.List;
import java.util.Map;

/**
 * 启动流程链路上下文：准备节点把请求整理为业务 ID、变量与业务扩展，
 * 后续节点按是否已有实例分别走续提交或新启动，并写入结果
 *
 * @author tuoyu
 */
@Data
public class StartProcessContext {

    /**
     * 启动流程请求
     */
    private final StartProcessBo startProcessBo;

    /**
     * 业务 ID（请求中的业务 ID 原值）
     */
    private String businessId;

    /**
     * 流程变量（请求中的同一个 Map）
     */
    private Map<String, Object> variables;

    /**
     * 流程实例的业务扩展信息（请求中的同一个对象）
     */
    private FlowInstanceBizExt bizExt;

    /**
     * 该业务 ID 已有的流程实例（续提交时使用）
     */
    private FlowInstance existingInstance;

    /**
     * 本次启动使用的流程定义
     */
    private Definition definition;

    /**
     * 新启动的流程实例
     */
    private Instance instance;

    /**
     * 新启动实例生成的任务
     */
    private List<Task> taskList;

    /**
     * 启动结果（实例 ID 与申请人任务 ID）
     */
    private RemoteStartProcessReturn startProcessReturn;

}
