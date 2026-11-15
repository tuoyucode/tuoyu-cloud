package org.tuoyu.workflow.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 跨模块传递的抄送人
 *
 * @author tuoyu
 */
@Data
public class RemoteFlowCopy implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 用户 ID
     */
    private Long userId;

    /**
     * 用户昵称
     */
    private String nickName;

}
