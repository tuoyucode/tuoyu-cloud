package org.tuoyu.workflow.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 流程实例的业务扩展信息（业务单据的编码与标题），随启动请求传入，各业务页面的列表直接展示
 *
 * @author tuoyu
 */
@Data
public class RemoteFlowInstanceBizExt implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID
     */
    private Long id;

    /**
     * 流程实例 ID
     */
    private Long instanceId;

    /**
     * 业务 ID
     */
    private String businessId;

    /**
     * 业务编码（单据号）
     */
    private String businessCode;

    /**
     * 业务标题
     */
    private String businessTitle;

}
