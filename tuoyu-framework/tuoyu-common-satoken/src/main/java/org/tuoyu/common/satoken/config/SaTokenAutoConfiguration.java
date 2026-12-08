package org.tuoyu.common.satoken.config;

import cn.dev33.satoken.dao.SaTokenDao;
import cn.dev33.satoken.jwt.StpLogicJwtForSimple;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.stp.StpUtil;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.PropertySource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.tuoyu.common.core.context.AuthDomainTenantBinder;
import org.tuoyu.common.core.context.AuthDomainTenantResolver;
import org.tuoyu.common.core.context.ContextPropagator;
import org.tuoyu.common.core.context.PermissionContext;
import org.tuoyu.common.core.context.UserContextProvider;
import org.tuoyu.common.core.factory.YmlPropertySourceFactory;
import org.tuoyu.common.core.service.PermissionService;
import org.tuoyu.common.satoken.auth.AuthWhitelistProperties;
import org.tuoyu.common.satoken.auth.RequestAuthenticator;
import org.tuoyu.common.satoken.context.SaTokenPermissionContext;
import org.tuoyu.common.satoken.context.SaTokenUserContext;
import org.tuoyu.common.satoken.dao.RedisSaTokenDao;
import org.tuoyu.common.satoken.domain.AuthDomainContext;
import org.tuoyu.common.satoken.domain.AuthDomainPermissionSource;
import org.tuoyu.common.satoken.domain.AuthDomainRegistry;
import org.tuoyu.common.satoken.domain.AuthDomainStpLogics;
import org.tuoyu.common.satoken.handler.SaTokenExceptionHandler;
import org.tuoyu.common.satoken.listener.OnlineTokenCleanupListener;
import org.tuoyu.common.satoken.permission.SessionPermissionSource;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Sa-Token 的框架配置，网关与各服务共用：
 * <ul>
 *     <li>令牌为 jwt-simple 模式，数据存放在 Redis 中（{@link RedisSaTokenDao}）；</li>
 *     <li>权限来自登录会话中的快照（{@link SessionPermissionSource}）；</li>
 *     <li>core 的当前用户与权限要求由 Sa-Token 提供（应用自己提供时不覆盖）；</li>
 *     <li>登录校验（{@link RequestAuthenticator}）与免登录白名单 {@code security.ignore.whites}；</li>
 *     <li>登录、权限异常的处理与令牌失效时的在线记录清理。</li>
 * </ul>
 * Sa-Token 的基础配置在模块自带的 {@code common-satoken.yml} 中，可以在公共配置中覆盖。
 *
 * @author tuoyu
 */
@AutoConfiguration
@EnableConfigurationProperties(AuthWhitelistProperties.class)
@PropertySource(value = "classpath:common-satoken.yml", factory = YmlPropertySourceFactory.class)
public class SaTokenAutoConfiguration {

    @Bean
    public StpLogic stpLogic() {
        return new StpLogicJwtForSimple();
    }

    @Bean
    public StpInterface stpInterface(ObjectProvider<PermissionService> permissionService,
                                     ObjectProvider<AuthDomainPermissionSource> domainSources) {
        Map<String, AuthDomainPermissionSource> sources = new LinkedHashMap<>();
        domainSources.orderedStream().forEach(source -> sources.putIfAbsent(source.domainType(), source));
        return new SessionPermissionSource(permissionService, sources);
    }

    @Bean
    public SaTokenDao saTokenDao() {
        return new RedisSaTokenDao();
    }

    @Bean
    public SaTokenExceptionHandler saTokenExceptionHandler() {
        return new SaTokenExceptionHandler();
    }

    @Bean
    @ConditionalOnMissingBean(UserContextProvider.class)
    public UserContextProvider saTokenUserContext() {
        return new SaTokenUserContext();
    }

    @Bean
    @ConditionalOnMissingBean(PermissionContext.class)
    public PermissionContext saTokenPermissionContext() {
        return new SaTokenPermissionContext();
    }

    @Bean
    public RequestAuthenticator requestAuthenticator(AuthWhitelistProperties whitelist, AuthDomainStpLogics domainLogics,
                                                     ObjectProvider<AuthDomainTenantResolver> tenantResolver,
                                                     ObjectProvider<AuthDomainTenantBinder> tenantBinder) {
        return new RequestAuthenticator(whitelist, authDomainRegistry(), domainLogics,
            tenantResolver.orderedStream().toList(), tenantBinder.getIfAvailable());
    }

    /**
     * 登录域声明：类路径中没有声明文件时为空注册表，登录校验与原有行为完全一致
     */
    @Bean
    public AuthDomainRegistry authDomainRegistry() {
        try {
            return new AuthDomainRegistry(new PathMatchingResourcePatternResolver(), StpUtil.TYPE);
        } catch (IOException e) {
            throw new IllegalStateException("读取登录域声明失败：" + AuthDomainRegistry.LOCATION, e);
        }
    }

    /**
     * 各登录域的 StpLogic（其他登录域的令牌校验；只要求登录，域内的业务身份由业务模块解释）
     */
    @Bean
    public AuthDomainStpLogics authDomainStpLogics(StpLogic stpLogic) {
        return new AuthDomainStpLogics(stpLogic);
    }

    /**
     * 登录域上下文随 @Async、虚拟线程与跨服务调用透传
     */
    @Bean
    public ContextPropagator authDomainContextPropagator() {
        return AuthDomainContext.propagator();
    }

    @Bean
    public OnlineTokenCleanupListener onlineTokenCleanupListener() {
        return new OnlineTokenCleanupListener();
    }

}
