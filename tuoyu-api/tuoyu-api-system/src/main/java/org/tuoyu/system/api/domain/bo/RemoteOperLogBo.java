package org.tuoyu.system.api.domain.bo;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 操作日志（跨模块传递，由各服务产生、系统模块写入 sys_oper_log）。
 * <p>
 * 操作人六个字段（用户、部门、客户端、设备、浏览器、操作系统）使日志能按用户与部门筛选。
 *
 * @author tuoyu
 */
@Data
@NoArgsConstructor
public class RemoteOperLogBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 日志主键
     */
    private Long operId;

    /**
     * 操作模块
     */
    private String title;

    /**
     * 业务类型（0 其它 1 新增 2 修改 3 删除……）
     */
    private Integer businessType;

    /**
     * 方法名称
     */
    private String method;

    /**
     * 请求方式
     */
    private String requestMethod;

    /**
     * 操作类别（0 其它 1 后台用户 2 手机端用户）
     */
    private Integer operatorType;

    /**
     * 操作人员
     */
    private String operName;

    /**
     * 部门名称
     */
    private String deptName;

    /**
     * 请求地址
     */
    private String operUrl;

    /**
     * 操作地址
     */
    private String operIp;

    /**
     * 操作地点
     */
    private String operLocation;

    /**
     * 请求参数
     */
    private String operParam;

    /**
     * 返回参数
     */
    private String jsonResult;

    /**
     * 状态（0 正常 1 异常）
     */
    private Integer status;

    /**
     * 错误消息
     */
    private String errorMsg;

    /**
     * 操作时间（操作发生的时间，日志可能异步写入）
     */
    private LocalDateTime operTime;

    /**
     * 消耗时间（毫秒）
     */
    private Long costTime;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

    /**
     * 操作用户 ID（列 user_id）
     */
    private Long userId;

    /**
     * 操作部门 ID（列 dept_id）
     */
    private Long deptId;

    /**
     * 客户端（列 client_key）
     */
    private String clientKey;

    /**
     * 设备类型（列 device_type）
     */
    private String deviceType;

    /**
     * 浏览器（列 browser）
     */
    private String browser;

    /**
     * 操作系统（列 os）
     */
    private String os;

}
