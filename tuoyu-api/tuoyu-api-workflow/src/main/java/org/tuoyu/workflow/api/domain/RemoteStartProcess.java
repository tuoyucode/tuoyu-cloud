package org.tuoyu.workflow.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 跨模块传递的启动流程请求：业务模块发起审批时使用
 *
 * @author tuoyu
 */
@Data
public class RemoteStartProcess implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 业务唯一值 ID
     */
    private String businessId;

    /**
     * 流程定义编码
     */
    private String flowCode;

    /**
     * 办理人（可不填，用于覆盖申请人节点的办理人）
     */
    private String handler;

    /**
     * 流程变量，前端会提交一个元素 {'entity': {业务详情数据对象}}
     */
    private Map<String, Object> variables;

    /**
     * 流程业务扩展信息
     */
    private RemoteFlowInstanceBizExt bizExt;

    public Map<String, Object> getVariables() {
        if (variables == null) {
            variables = new HashMap<>(16);
            return variables;
        }
        variables.entrySet().removeIf(entry -> Objects.isNull(entry.getValue()));
        return variables;
    }

    public RemoteFlowInstanceBizExt getBizExt() {
        if (bizExt == null) {
            bizExt = new RemoteFlowInstanceBizExt();
        }
        return bizExt;
    }

}
