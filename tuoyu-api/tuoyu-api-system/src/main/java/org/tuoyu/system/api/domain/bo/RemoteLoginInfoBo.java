package org.tuoyu.system.api.domain.bo;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 登录日志（跨模块传递，由认证服务产生、系统模块写入 sys_login_info）
 *
 * @author tuoyu
 */
@Data
@NoArgsConstructor
public class RemoteLoginInfoBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 日志主键
     */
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
     * 登录状态（0 成功 1 失败）
     */
    private String status;

    /**
     * 提示消息
     */
    private String msg;

    /**
     * 登录时间（登录发生的时间，日志可能异步写入）
     */
    private LocalDateTime loginTime;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}
