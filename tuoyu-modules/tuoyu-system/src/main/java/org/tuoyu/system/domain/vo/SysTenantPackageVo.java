package org.tuoyu.system.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.tuoyu.system.domain.SysTenantPackage;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 租户套餐视图（列表、详情、下拉）。详情与下拉带出套餐包含的菜单
 *
 * @author tuoyu
 */
@Data
@AutoMapper(target = SysTenantPackage.class)
public class SysTenantPackageVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 套餐编号
     */
    private Long packageId;

    /**
     * 套餐名称
     */
    private String packageName;

    /**
     * 状态（0 正常 1 停用）
     */
    private String status;

    /**
     * 备注
     */
    private String remark;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 套餐包含的菜单
     */
    private List<Long> menuIds;

}
