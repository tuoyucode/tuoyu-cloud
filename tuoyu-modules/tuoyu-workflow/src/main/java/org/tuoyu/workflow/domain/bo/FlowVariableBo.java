package org.tuoyu.workflow.domain.bo;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 修改流程变量请求对象
 *
 * @author tuoyu
 */
@Data
public class FlowVariableBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 流程实例 ID
     */
    @NotNull(message = "流程实例id为空")
    private Long instanceId;

    /**
     * 流程变量键
     */
    @NotNull(message = "流程变量key为空")
    private String key;

    /**
     * 流程变量值
     */
    @NotNull(message = "流程变量value为空")
    private String value;

}
