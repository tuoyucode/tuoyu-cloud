package org.tuoyu.common.satoken.domain;

import java.util.List;

/**
 * 其他登录域的权限来源：Sa-Token 的鉴权注解（{@code @SaCheckPermission}、{@code @SaCheckRole}）按注解的
 * {@code type} 校验对应的登录域，权限与角色的查询会带域标识到达全局唯一的 {@code StpInterface}；
 * 后台默认域的来源是固定的（会话中的权限快照与后台权限服务），其他登录域各自提供本接口的实现，
 * 没有实现或实现没有覆盖的域一律按没有权限处理，不会回退到后台。
 * <p>
 * 实现注册为 Spring Bean 即生效。
 *
 * @author tuoyu
 */
public interface AuthDomainPermissionSource {

    /**
     * @return 本来源服务的登录域标识（loginType）
     */
    String domainType();

    /**
     * @param loginId 该域的登录主体
     * @return 该主体的权限码；没有时返回空列表
     */
    List<String> getPermissions(Object loginId);

    /**
     * @param loginId 该域的登录主体
     * @return 该主体的角色标识；没有时返回空列表
     */
    List<String> getRoles(Object loginId);

}
