package org.tuoyu.workflow.domain.bo;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 作废流程请求对象
 *
 * @author tuoyu
 */
@Data
public class FlowInvalidBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 流程实例 ID
     */
    @NotNull(message = "流程实例id为空")
    private Long id;

    /**
     * 作废原因
     */
    private String comment;

}
