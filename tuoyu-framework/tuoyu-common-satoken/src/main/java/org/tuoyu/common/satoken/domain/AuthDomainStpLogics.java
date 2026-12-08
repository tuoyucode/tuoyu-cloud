package org.tuoyu.common.satoken.domain;

import cn.dev33.satoken.jwt.StpLogicJwtForSimple;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.stp.StpUtil;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 各登录域的 {@link StpLogic}：域标识即 Sa-Token 的 loginType，不同域的令牌、会话与互踢互不相通。
 * <p>
 * 后台默认域使用容器中的主 {@code StpLogic}（jwt-simple）；其他域按需创建同样为 jwt-simple 的实例，
 * 配置（令牌名称、有效期等）继承全局的 Sa-Token 配置。实例按域缓存，网关与服务用同样的方式创建，
 * 两边可以校验同一个域的令牌（会话数据在共享的 Redis 中）。
 *
 * @author tuoyu
 */
public class AuthDomainStpLogics {

    private final StpLogic defaultLogic;

    private final Map<String, StpLogic> logics = new ConcurrentHashMap<>();

    public AuthDomainStpLogics(StpLogic defaultLogic) {
        this.defaultLogic = defaultLogic;
    }

    /**
     * @param type 域标识（loginType）
     * @return 该域的 StpLogic；默认域返回容器中的主实例
     */
    public StpLogic get(String type) {
        if (defaultLogic.getLoginType().equals(type) || StpUtil.TYPE.equals(type)) {
            return defaultLogic;
        }
        // 带域标识的构造器只注册该域，不影响后台默认域在 SaManager 中的注册
        return logics.computeIfAbsent(type, StpLogicJwtForSimple::new);
    }

}
