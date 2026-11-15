package org.tuoyu.workflow.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 流程节点扩展属性解析结果：按钮权限、抄送对象与自定义参数
 *
 * @author tuoyu
 */
@Data
public class NodeExtVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 节点按钮权限
     */
    private List<ButtonPermissionVo> buttonPermissions;

    /**
     * 抄送对象（已转换为用户 ID）
     */
    private Set<String> copySettings;

    /**
     * 节点自定义参数
     */
    private Map<String, String> variables;

}
