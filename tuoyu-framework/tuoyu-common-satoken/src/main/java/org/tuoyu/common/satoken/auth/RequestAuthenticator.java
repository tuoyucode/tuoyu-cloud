package org.tuoyu.common.satoken.auth;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.stp.StpUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.AntPathMatcher;
import org.tuoyu.common.core.context.AuthDomainTenantBinder;
import org.tuoyu.common.core.context.AuthDomainTenantResolver;
import org.tuoyu.common.core.utils.NetUtils;
import org.tuoyu.common.core.utils.ServletUtils;
import org.tuoyu.common.core.utils.StringUtils;
import org.tuoyu.common.satoken.domain.AuthDomainContext;
import org.tuoyu.common.satoken.domain.AuthDomainDeclaration;
import org.tuoyu.common.satoken.domain.AuthDomainRegistry;
import org.tuoyu.common.satoken.domain.AuthDomainStpLogics;
import org.tuoyu.common.satoken.handler.NotLoginMessage;
import org.tuoyu.common.satoken.utils.LoginHelper;

import java.util.List;

/**
 * 请求的登录校验，网关与各服务共用（登录校验下沉到各服务）。先把完整路径解析到登录域
 * （{@link AuthDomainRegistry}，未命中任何声明时为后台默认域），再按域校验：
 * <ol>
 *     <li>后台默认域（现有行为不变）：白名单中的路径不校验；必须已登录；请求的客户端 ID（请求头或参数
 *     {@code clientid}）必须与令牌中的一致；客户端配置了可访问路径、IP 白名单时，按它们校验；</li>
 *     <li>其他登录域（例如消费者域，声明在各模块的 jar 中）：该域声明 ignores 中的路径不校验；否则必须持有
 *     该域的有效令牌（按域的 loginType 校验，与后台令牌互不相通），通过后解析可信租户并写入
 *     {@link AuthDomainContext}。客户端 ID、可访问路径与 IP 白名单属于后台的客户端体系，不用于其他域。</li>
 * </ol>
 * 路径一律使用完整路径（前端访问的路径）。服务收到的请求已被网关去掉前缀，由 {@link #fullPath} 还原。
 * <p>
 * 白名单与客户端可访问路径只按规范写法的路径匹配（见 {@link #isCanonicalPath}）：Web 容器路由时会解析 {@code ..}、
 * 去掉路径参数，按原文匹配会让 {@code /白名单路径/../受保护路径} 之类的写法通过校验后访问到另一个接口。
 *
 * @author tuoyu
 */
@Slf4j
public class RequestAuthenticator {

    /**
     * 网关转发时写入的前缀（被去掉的第一段路径）
     */
    public static final String FORWARDED_PREFIX = "X-Forwarded-Prefix";

    private static final String CLIENT_RULE_SEPARATOR_REGEX = "[,;\\r\\n]+";

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    private final AuthWhitelistProperties whitelist;

    private final AuthDomainRegistry domains;

    private final AuthDomainStpLogics domainLogics;

    private final List<AuthDomainTenantResolver> tenantResolvers;

    private final AuthDomainTenantBinder tenantBinder;

    /**
     * @param whitelist 后台默认域的免登录白名单。没有任何其他登录域时，登录校验与原有行为完全一致
     */
    public RequestAuthenticator(AuthWhitelistProperties whitelist) {
        this(whitelist, new AuthDomainRegistry(), null, null, null);
    }

    /**
     * @param whitelist    后台默认域的免登录白名单
     * @param domains      登录域声明；没有任何声明时登录校验与原有行为完全一致
     * @param domainLogics 各域的 StpLogic；其他登录域只在此不为 null 时校验（只有声明没有实现时按未登录拒绝）
     */
    public RequestAuthenticator(AuthWhitelistProperties whitelist, AuthDomainRegistry domains, AuthDomainStpLogics domainLogics) {
        this(whitelist, domains, domainLogics, null, null);
    }

    /**
     * @param tenantResolvers 其他登录域的可信租户解析，按 {@code @Order} 排序；解析时取第一个返回结果非空的，
     *                        为空列表或都解析不到时该域的请求没有租户上下文，访问按租户隔离的数据会因缺少租户被拒绝
     * @param tenantBinder    租户上下文的绑定；为 null 时解析出的租户只保存在 {@link AuthDomainContext} 中
     */
    public RequestAuthenticator(AuthWhitelistProperties whitelist, AuthDomainRegistry domains, AuthDomainStpLogics domainLogics,
                                List<AuthDomainTenantResolver> tenantResolvers, AuthDomainTenantBinder tenantBinder) {
        this.whitelist = whitelist;
        this.domains = domains;
        this.domainLogics = domainLogics;
        this.tenantResolvers = tenantResolvers == null ? List.of() : List.copyOf(tenantResolvers);
        this.tenantBinder = tenantBinder;
    }

    /**
     * @param path 完整路径
     * @return 是否在免登录白名单中
     */
    public boolean isWhitelisted(String path) {
        return isCanonicalPath(path) && whitelist.getWhites().stream().anyMatch(pattern -> PATH_MATCHER.match(pattern, path));
    }

    /**
     * 是否为规范写法的路径：以 {@code /} 开头，不含路径参数（{@code ;}）、编码字符（{@code %}）、反斜杠、连续的斜杠，
     * 也没有 {@code .} 或 {@code ..} 段。浏览器与前端发出的请求都是这种写法；其他写法不参与白名单与可访问路径的匹配
     *
     * @param path 请求路径
     * @return 是否为规范写法
     */
    public static boolean isCanonicalPath(String path) {
        if (path == null || !path.startsWith("/") || path.contains("//")) {
            return false;
        }
        if (path.indexOf(';') >= 0 || path.indexOf('%') >= 0 || path.indexOf('\\') >= 0) {
            return false;
        }
        for (String segment : path.split("/")) {
            if (".".equals(segment) || "..".equals(segment)) {
                return false;
            }
        }
        return true;
    }

    /**
     * 校验登录与客户端规则，白名单与域内免登录路径直接通过，不做声明摘要比对
     *
     * @param request 请求
     * @param path    完整路径
     * @throws NotLoginException      未登录，或客户端 ID 与令牌不一致
     * @throws NotPermissionException 客户端不允许访问该路径，或来源 IP 不在白名单
     */
    public void authenticate(HttpServletRequest request, String path) {
        authenticate(request, path, null, false);
    }

    /**
     * @param gatewayDigestHeader 请求头 {@code X-Auth-Domain-Digest} 的原始值（网关写入的各域声明摘要），可以为 null
     * @param compareDigest       是否比对声明摘要：只在请求经过网关（same-token 校验开启）且本服务有声明时为 true；
     *                            比对只针对请求所属的域，网关多带的、本服务没有的域不影响其他域
     */
    public void authenticate(HttpServletRequest request, String path, String gatewayDigestHeader, boolean compareDigest) {
        AuthDomainDeclaration domain = domains.resolve(path);
        if (domain != null) {
            authenticateDomain(request, path, domain, gatewayDigestHeader, compareDigest);
            return;
        }
        authenticateAdmin(request, path);
    }

    /**
     * 后台默认域：现有行为不变（白名单、登录、客户端 ID、可访问路径、IP 白名单）
     */
    private void authenticateAdmin(HttpServletRequest request, String path) {
        if (isWhitelisted(path)) {
            return;
        }
        StpUtil.checkLogin();

        String headerCid = request.getHeader(LoginHelper.CLIENT_KEY);
        String paramCid = ServletUtils.getParameter(LoginHelper.CLIENT_KEY);
        String clientId = tokenExtra(LoginHelper.CLIENT_KEY);
        if (!StringUtils.equalsAny(clientId, headerCid, paramCid)) {
            // 不传令牌：Sa-Token 会把它拼进异常消息，消息会原样返回给客户端并写进日志
            throw NotLoginException.newInstance(StpUtil.getLoginType(), NotLoginMessage.CLIENT_MISMATCH, "客户端ID与Token不匹配", null);
        }

        String accessPath = tokenExtra(LoginHelper.CLIENT_ACCESS_PATH_KEY);
        if (StringUtils.isNotBlank(accessPath)) {
            List<String> rules = StringUtils.str2List(accessPath, CLIENT_RULE_SEPARATOR_REGEX, true, true);
            if (!isCanonicalPath(path) || !StringUtils.matches(path, rules)) {
                throw new NotPermissionException("当前客户端未授权访问该接口路径");
            }
        }

        String ipWhitelist = tokenExtra(LoginHelper.CLIENT_IP_WHITELIST_KEY);
        if (StringUtils.isNotBlank(ipWhitelist)) {
            String clientIp = ServletUtils.getClientIP(request);
            List<String> rules = StringUtils.str2List(ipWhitelist, CLIENT_RULE_SEPARATOR_REGEX, true, true);
            if (rules.stream().noneMatch(rule -> NetUtils.isMatchIpRule(rule, clientIp))) {
                throw new NotPermissionException("当前客户端IP不在白名单内");
            }
        }
    }

    /**
     * 其他登录域：域内免登录路径直接通过；必须持有该域的有效令牌，通过后解析可信租户并写入域上下文
     */
    private void authenticateDomain(HttpServletRequest request, String path, AuthDomainDeclaration domain,
                                    String gatewayDigestHeader, boolean compareDigest) {
        String type = domain.getType();
        if (compareDigest && !domainDigestMatches(domain, gatewayDigestHeader)) {
            // 网关对该域声明的摘要与本服务不一致：网关对该域路径的放行判断不可信，按未登录拒绝
            log.warn("网关带来的登录域 {} 声明摘要与本服务不一致，该域的请求将被拒绝。"
                + "请检查网关与各服务是否按同一版本的声明构建（网关 {}，本服务 {}）",
                type, domainDigestOf(gatewayDigestHeader, type), domains.digestOf(type));
            throw NotLoginException.newInstance(type, NotLoginException.NOT_TOKEN, null, null);
        }
        if (domains.isIgnored(domain, path)) {
            return;
        }
        if (domainLogics == null) {
            // 只有声明没有实现（网关打包了声明但本服务未提供该域的登录校验），按未登录拒绝
            throw NotLoginException.newInstance(type, NotLoginException.NOT_TOKEN, null, null);
        }
        StpLogic logic = domainLogics.get(type);
        if (!logic.isLogin()) {
            throw NotLoginException.newInstance(type, NotLoginException.NOT_TOKEN, null, null);
        }
        Object loginId = logic.getLoginId();
        String tenantId = null;
        for (AuthDomainTenantResolver resolver : tenantResolvers) {
            tenantId = resolver.tenantId(type, loginId);
            if (tenantId != null) {
                break;
            }
        }
        AutoCloseable tenantScope = tenantId != null && tenantBinder != null ? tenantBinder.bind(tenantId) : null;
        AuthDomainContext.set(type, String.valueOf(loginId), tenantId, tenantScope);
    }

    /**
     * 网关带来的摘要中，本域的条目与本服务的声明是否一致。比对只针对请求所属的域：
     * 网关打包的声明是启用的全部业务模块，各服务只带上自己负责的域，全集必然不同；
     * 网关没有本域的条目（网关不认识该域）或摘要不同，都按不一致处理
     */
    private boolean domainDigestMatches(AuthDomainDeclaration domain, String gatewayDigestHeader) {
        String expected = domains.digestOf(domain.getType());
        return expected.equals(domainDigestOf(gatewayDigestHeader, domain.getType()));
    }

    /**
     * 解析网关摘要头（{@code 域标识=摘要,域标识=摘要}）中指定域的条目；头为空或没有该域时为空串
     */
    static String domainDigestOf(String gatewayDigestHeader, String type) {
        if (StringUtils.isBlank(gatewayDigestHeader)) {
            return "";
        }
        for (String entry : gatewayDigestHeader.split(",")) {
            int equals = entry.indexOf('=');
            if (equals > 0 && type.equals(entry.substring(0, equals))) {
                return entry.substring(equals + 1);
            }
        }
        return "";
    }

    /**
     * 还原完整路径：网关去掉了第一段路径并写入 {@value #FORWARDED_PREFIX}；没有去掉前缀的路由（请求路径本来就以它开头）
     * 与单体（没有这个请求头）直接使用请求路径。
     * <p>
     * 调用方必须先确认请求来自网关（same-token 校验通过），否则请求头不可信。
     *
     * @param requestUri      请求路径
     * @param forwardedPrefix 网关写入的前缀，可以为空
     * @return 完整路径
     */
    public static String fullPath(String requestUri, String forwardedPrefix) {
        if (StringUtils.isBlank(forwardedPrefix) || !forwardedPrefix.startsWith("/")) {
            return requestUri;
        }
        String prefix = forwardedPrefix.endsWith("/") ? forwardedPrefix.substring(0, forwardedPrefix.length() - 1) : forwardedPrefix;
        if (requestUri.equals(prefix) || requestUri.startsWith(prefix + "/")) {
            return requestUri;
        }
        return prefix + (requestUri.startsWith("/") ? requestUri : "/" + requestUri);
    }

    private static String tokenExtra(String key) {
        Object extra = StpUtil.getExtra(key);
        return extra == null ? null : extra.toString();
    }

}
