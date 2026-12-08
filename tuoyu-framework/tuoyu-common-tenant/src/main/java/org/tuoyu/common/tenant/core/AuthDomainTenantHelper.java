package org.tuoyu.common.tenant.core;

import org.tuoyu.common.core.context.AuthDomainTenantBinder;

/**
 * 其他登录域（后台之外的第二类登录方）的租户绑定：登录域解析出的可信租户经
 * {@link AuthDomainTenantBinder} 在请求进入时建立租户上下文，请求结束关闭。
 * 租户的 SQL 隔离、失败闭合与透传都与后台一致；可信租户的解析规则由登录域的业务模块提供。
 *
 * @author tuoyu
 */
public class AuthDomainTenantHelper implements AuthDomainTenantBinder {

    @Override
    public AutoCloseable bind(String tenantId) {
        return TenantHelper.enter(tenantId, false);
    }

}
