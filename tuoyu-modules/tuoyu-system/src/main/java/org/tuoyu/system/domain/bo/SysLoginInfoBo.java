package org.tuoyu.system.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.tuoyu.system.domain.SysLoginInfo;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 登录日志对象（列表条件与写入）。日志由框架的事件监听器产生，不需要前端校验
 *
 * @author tuoyu
 */
@Data
@AutoMapper(target = SysLoginInfo.class, reverseConvertGenerate = false)
public class SysLoginInfoBo {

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
     * 登录时间
     */
    private LocalDateTime loginTime;

    /**
     * 请求参数（区间查询的起止值）
     */
    private Map<String, Object> params = new HashMap<>();

}
