package org.tuoyu.workflow.domain.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 撤销流程请求对象
 *
 * @author tuoyu
 */
@Data
public class FlowCancelBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 业务 ID
     */
    @NotBlank(message = "业务ID不能为空")
    private String businessId;

    /**
     * 撤销原因
     */
    private String message;

}
