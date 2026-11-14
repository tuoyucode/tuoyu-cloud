package org.tuoyu.system.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 登录日志实体。
 * <p>
 * 日志表没有创建者等审计字段，不继承实体基类；{@code tenantId} 在插入时由框架按当前租户填写。
 *
 * @author tuoyu
 */
@Data
@TableName("sys_login_info")
public class SysLoginInfo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 租户编号
     */
    private String tenantId;

    /**
     * 日志主键
     */
    @TableId("info_id")
    private Long infoId;

    /**
     * 用户账号（用户名、手机号或邮箱）
     */
    private String userName;

    /**
     * 客户端
     */
    private String clientKey;

    /**
     * 设备类型
     */
    private String deviceType;

    /**
     * 登录状态（0 成功 1 失败）
     */
    private String status;

    /**
     * 登录 IP 地址
     */
    private String ipaddr;

    /**
     * 登录地点
     */
    private String loginLocation;

    /**
     * 浏览器类型
     */
    private String browser;

    /**
     * 操作系统
     */
    private String os;

    /**
     * 提示消息
     */
    private String msg;

    /**
     * 登录时间
     */
    private LocalDateTime loginTime;

}
