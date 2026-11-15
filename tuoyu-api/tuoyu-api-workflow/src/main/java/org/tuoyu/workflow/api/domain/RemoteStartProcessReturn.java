package org.tuoyu.workflow.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 启动流程的结果：流程实例 ID 与申请人任务 ID
 *
 * @author tuoyu
 */
@Data
public class RemoteStartProcessReturn implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 流程实例 ID
     */
    private Long processInstanceId;

    /**
     * 申请人任务 ID
     */
    private Long taskId;

}
