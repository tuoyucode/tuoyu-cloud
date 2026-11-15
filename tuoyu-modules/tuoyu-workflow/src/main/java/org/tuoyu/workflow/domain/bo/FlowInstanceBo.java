package org.tuoyu.workflow.domain.bo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 流程实例查询对象
 *
 * @author tuoyu
 */
@Data
public class FlowInstanceBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 流程名称
     */
    private String flowName;

    /**
     * 流程编码
     */
    private String flowCode;

    /**
     * 发起人用户 ID
     */
    private String startUserId;

    /**
     * 业务 ID
     */
    private String businessId;

    /**
     * 分类 ID（字符串）
     */
    private String category;

    /**
     * 节点名称
     */
    private String nodeName;

    /**
     * 发起人用户 ID 列表（按发起人筛选）
     */
    private List<String> createByIds;

}
