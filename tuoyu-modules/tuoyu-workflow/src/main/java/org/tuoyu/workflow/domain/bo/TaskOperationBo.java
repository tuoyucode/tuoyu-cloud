package org.tuoyu.workflow.domain.bo;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.tuoyu.common.core.validate.OnCreate;
import org.tuoyu.common.core.validate.OnUpdate;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 任务运行时操作（委派、转办、加签、减签）请求对象
 *
 * @author tuoyu
 */
@Data
public class TaskOperationBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 委派 / 转办人 ID
     */
    @NotNull(message = "委派/转办人id不能为空", groups = {OnCreate.class})
    private String userId;

    /**
     * 加签 / 减签人 ID 列表
     */
    @NotNull(message = "加签/减签id不能为空", groups = {OnUpdate.class})
    private List<String> userIds;

    /**
     * 任务 ID
     */
    @NotNull(message = "任务id不能为空")
    private Long taskId;

    /**
     * 消息类型
     */
    private List<String> messageType;

    /**
     * 通知内容
     */
    private String message;

}
