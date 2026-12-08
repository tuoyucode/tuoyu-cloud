package org.tuoyu.common.core.context;

/**
 * 其他登录域认证通过后的租户解析：把该域的登录主体映射为可信租户。
 * 解析必须基于可信来源（例如渠道应用与店铺的登记关系），不接受请求参数中的租户。
 * 实现注册为 Spring Bean 即生效；没有实现或返回 null 时，该请求没有租户上下文，
 * 访问按租户隔离的数据会因缺少租户被拒绝。
 *
 * @author tuoyu
 */
public interface AuthDomainTenantResolver {

    /**
     * @param domainType 登录域标识（loginType）
     * @param loginId    该域的登录主体
     * @return 可信租户；解析不到时为 null（该请求将没有租户上下文）
     */
    String tenantId(String domainType, Object loginId);

}
