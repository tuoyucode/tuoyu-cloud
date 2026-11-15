package org.tuoyu.workflow.domain.vo;

import lombok.Data;
import org.tuoyu.workflow.common.enums.ButtonPermissionEnum;

import java.io.Serial;
import java.io.Serializable;

/**
 * 节点按钮权限视图：办理页面按它显示操作按钮
 *
 * @author tuoyu
 */
@Data
public class ButtonPermissionVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 按钮值，对应 {@link ButtonPermissionEnum} 的取值
     */
    private String code;

    /**
     * 按钮值（与 code 相同含义，保留给前端既有的字段名）
     */
    private String value;

    /**
     * 是否显示
     */
    private Boolean show;

    public ButtonPermissionVo() {
    }

    /**
     * @param code 按钮值
     * @param show 是否显示
     */
    public ButtonPermissionVo(String code, Boolean show) {
        this.code = code;
        this.show = show;
    }

}
