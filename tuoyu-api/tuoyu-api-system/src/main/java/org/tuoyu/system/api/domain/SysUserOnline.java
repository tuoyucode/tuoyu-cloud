package org.tuoyu.system.api.domain;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 在线会话（登录成功后写入缓存，在线用户监控与个人中心的在线设备从这里读取）。
 * <p>
 * {@code tokenId} 是令牌原值，只在缓存与模块间传递时存在，返回给前端的视图统一换成会话编号。
 *
 * @author tuoyu
 */
@Data
@NoArgsConstructor
public class SysUserOnline implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 令牌 ID（令牌原值）
     */
    private String tokenId;

    /**
     * 部门名称
     */
    private String deptName;

    /**
     * 用户账号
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
     * 登录时间（毫秒时间戳）
     */
    private Long loginTime;

}
