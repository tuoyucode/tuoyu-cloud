package org.tuoyu.common.core.context;

/**
 * 其他登录域（后台之外的第二类登录方）认证通过后的租户绑定：按登录域解析出的可信租户建立租户上下文，
 * 请求结束时关闭。实现注册为 Spring Bean 即生效；没有实现时其他登录域的请求没有租户上下文，
 * 访问按租户隔离的数据会因缺少租户被拒绝（与框架的失败闭合一致）。
 *
 * @author tuoyu
 */
public interface AuthDomainTenantBinder {

    /**
     * 为当前请求建立租户上下文
     *
     * @param tenantId 登录域解析出的可信租户
     * @return 请求结束时关闭，恢复之前的租户状态
     */
    AutoCloseable bind(String tenantId);

}
