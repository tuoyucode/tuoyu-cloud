package org.tuoyu.system.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.tuoyu.common.core.validate.OnCreate;
import org.tuoyu.common.core.validate.OnUpdate;
import org.tuoyu.system.domain.SysSocial;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 第三方账号绑定对象（新增、修改时按分组校验必填项）
 *
 * @author tuoyu
 */
@Data
@NoArgsConstructor
@AutoMapper(target = SysSocial.class, reverseConvertGenerate = false)
public class SysSocialBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @NotNull(message = "主键不能为空", groups = {OnUpdate.class})
    private Long id;

    /**
     * 第三方平台的唯一 ID（来源 + 平台用户 ID）
     */
    @NotBlank(message = "的唯一ID不能为空", groups = {OnCreate.class, OnUpdate.class})
    private String authId;

    /**
     * 第三方来源（gitee、dingtalk……）
     */
    @NotBlank(message = "用户来源不能为空", groups = {OnCreate.class, OnUpdate.class})
    private String source;

    /**
     * 用户的授权令牌
     */
    @NotBlank(message = "用户的授权令牌不能为空", groups = {OnCreate.class, OnUpdate.class})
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
     * 用户的 ID（数字字段，用非空约束）
     */
    @NotNull(message = "用户的 ID不能为空", groups = {OnCreate.class, OnUpdate.class})
    private Long userId;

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

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}
