package org.tuoyu.workflow.domain.bo;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 流程任务查询对象
 *
 * @author tuoyu
 */
@Data
public class FlowTaskBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 节点名称
     */
    private String nodeName;

    /**
     * 流程名称
     */
    private String flowName;

    /**
     * 流程编码
     */
    private String flowCode;

    /**
     * 分类 ID（字符串）
     */
    private String category;

    /**
     * 流程实例 ID
     */
    private Long instanceId;

    /**
     * 流程状态
     */
    private String flowStatus;

    /**
     * 办理人存储标识
     */
    private List<String> permissionList;

    /**
     * 发起人用户 ID 列表（按发起人筛选）
     */
    private List<Long> createByIds;

    /**
     * 请求参数（区间查询的 beginTime、endTime）
     */
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private Map<String, Object> params = new HashMap<>();

}
