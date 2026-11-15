package org.tuoyu.workflow.domain.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.tuoyu.common.core.validate.OnCreate;
import org.tuoyu.workflow.domain.FlowInstanceBizExt;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 启动流程请求对象
 *
 * @author tuoyu
 */
@Data
public class StartProcessBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 业务唯一值 ID
     */
    @NotBlank(message = "业务ID不能为空", groups = {OnCreate.class})
    private String businessId;

    /**
     * 流程定义编码
     */
    @NotBlank(message = "流程定义编码不能为空", groups = {OnCreate.class})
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
    private FlowInstanceBizExt bizExt;

    public Map<String, Object> getVariables() {
        if (variables == null) {
            variables = new HashMap<>(16);
            return variables;
        }
        variables.entrySet().removeIf(entry -> Objects.isNull(entry.getValue()));
        return variables;
    }

    public FlowInstanceBizExt getBizExt() {
        if (bizExt == null) {
            bizExt = new FlowInstanceBizExt();
        }
        return bizExt;
    }

}
