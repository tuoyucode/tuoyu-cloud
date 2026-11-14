package org.tuoyu.system.domain.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.tuoyu.system.domain.SysSocial;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 第三方账号绑定视图（个人中心的绑定列表）。
 * <p>
 * 令牌、授权码与密钥类字段不输出到 JSON；跨模块转换不经 JSON，令牌照常带给认证服务。
 *
 * @author tuoyu
 */
@Data
@AutoMapper(target = SysSocial.class)
public class SysSocialVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private Long id;

    /**
     * 用户的 ID
     */
    private Long userId;

    /**
     * 第三方平台的唯一 ID（来源 + 平台用户 ID）
     */
    private String authId;

    /**
     * 第三方来源（gitee、dingtalk……）
     */
    private String source;

    /**
     * 用户的授权令牌（不下发）
     */
    @JsonIgnore
    private String accessToken;

    /**
     * 令牌有效期（秒）
     */
    private int expireIn;

    /**
     * 刷新令牌（不下发）
     */
    @JsonIgnore
    private String refreshToken;

    /**
     * 平台用户的开放 ID
     */
    private String openId;

    /**
     * 平台用户的账号
     */
    private String userName;

    /**
     * 平台用户的昵称
     */
    private String nickName;

    /**
     * 平台用户的邮箱
     */
    private String email;

    /**
     * 平台用户的头像
     */
    private String avatar;

    /**
     * 授权码（不下发）
     */
    @JsonIgnore
    private String accessCode;

    /**
     * 平台用户的unionId
     */
    private String unionId;

    /**
     * 授权范围
     */
    private String scope;

    /**
     * 令牌类型
     */
    private String tokenType;

    /**
     * ID 令牌（不下发）
     */
    @JsonIgnore
    private String idToken;

    /**
     * MAC 算法
     */
    private String macAlgorithm;

    /**
     * MAC 密钥（不下发）
     */
    @JsonIgnore
    private String macKey;

    /**
     * 授权码（code，不下发）
     */
    @JsonIgnore
    private String code;

    /**
     * OAuth 令牌（不下发）
     */
    @JsonIgnore
    private String oauthToken;

    /**
     * OAuth 令牌密钥（不下发）
     */
    @JsonIgnore
    private String oauthTokenSecret;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

}
