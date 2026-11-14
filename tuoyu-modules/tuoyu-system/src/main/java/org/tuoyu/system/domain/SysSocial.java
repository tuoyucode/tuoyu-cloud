package org.tuoyu.system.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.tuoyu.common.mybatis.core.domain.TenantEntity;

import java.io.Serial;

/**
 * 第三方账号绑定实体（按租户隔离，令牌字段只在认证服务间传递）
 *
 * @author tuoyu
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_social")
public class SysSocial extends TenantEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId("id")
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
     * 用户的授权令牌
     */
    private String accessToken;

    /**
     * 令牌有效期（秒）
     */
    private int expireIn;

    /**
     * 刷新令牌
     */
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
     * 授权码
     */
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
     * ID 令牌
     */
    private String idToken;

    /**
     * MAC 算法
     */
    private String macAlgorithm;

    /**
     * MAC 密钥
     */
    private String macKey;

    /**
     * 授权码（code）
     */
    private String code;

    /**
     * OAuth 令牌
     */
    private String oauthToken;

    /**
     * OAuth 令牌密钥
     */
    private String oauthTokenSecret;

}
