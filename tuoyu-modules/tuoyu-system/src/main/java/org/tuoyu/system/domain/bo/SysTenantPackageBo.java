package org.tuoyu.system.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.tuoyu.common.core.validate.OnCreate;
import org.tuoyu.common.core.validate.OnUpdate;
import org.tuoyu.system.domain.SysTenantPackage;

import java.io.Serial;
import java.io.Serializable;

/**
 * 租户套餐对象（新增、修改、列表条件）
 *
 * @author tuoyu
 */
@Data
@AutoMapper(target = SysTenantPackage.class, reverseConvertGenerate = false)
public class SysTenantPackageBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 套餐编号
     */
    @NotNull(message = "套餐编号不能为空", groups = OnUpdate.class)
    private Long packageId;

    /**
     * 套餐名称
     */
    @NotBlank(message = "套餐名称不能为空", groups = {OnCreate.class, OnUpdate.class})
    @Size(max = 50, message = "套餐名称长度不能超过{max}个字符")
    private String packageName;

    /**
     * 套餐包含的菜单（空数组表示没有菜单）
     */
    @NotNull(message = "套餐菜单不能为空", groups = {OnCreate.class, OnUpdate.class})
    private Long[] menuIds;

    /**
     * 状态（0 正常 1 停用）
     */
    private String status;

    /**
     * 备注
     */
    @Size(max = 500, message = "备注长度不能超过{max}个字符")
    private String remark;

}
