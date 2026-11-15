package org.tuoyu.workflow.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 跨模块传递的办理任务请求：业务模块办理（审批）自己的单据时使用
 *
 * @author tuoyu
 */
@Data
public class RemoteCompleteTask implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 任务 ID
     */
    private Long taskId;

    /**
     * 附件 ID
     */
    private String fileId;

    /**
     * 抄送人员
     */
    private List<RemoteFlowCopy> flowCopyList;

    /**
     * 消息类型（1站内信 2邮箱 3短信）
     */
    private List<String> messageType;

    /**
     * 审批意见
     */
    private String message;

    /**
     * 消息通知内容
     */
    private String notice;

    /**
     * 办理人（可不填，用于覆盖当前节点办理人）
     */
    private String handler;

    /**
     * 流程变量；调用方可以设置 ignore 等内部变量（后台办理没有用户信息）
     */
    private Map<String, Object> variables;

    /**
     * 扩展变量（逗号分隔的 ossId）
     */
    private String ext;

    public Map<String, Object> getVariables() {
        if (variables == null) {
            variables = new HashMap<>(16);
            return variables;
        }
        variables.entrySet().removeIf(entry -> Objects.isNull(entry.getValue()));
        return variables;
    }

}
