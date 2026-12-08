package org.tuoyu.common.satoken.auth;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.tuoyu.common.satoken.domain.AuthDomainContext;
import org.tuoyu.common.satoken.domain.AuthDomainRegistry;
import org.tuoyu.common.satoken.domain.AuthDomainStpLogics;
import org.tuoyu.common.satoken.support.SaTokenTestEnv;
import org.tuoyu.common.satoken.utils.LoginHelper;
import org.tuoyu.system.api.model.LoginUser;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

@DisplayName("登录校验：白名单、必须登录、客户端 ID 一致、客户端可访问路径与 IP 白名单")
class RequestAuthenticatorTest {

    private static final String CLIENT_ID = "client-1";

    private SaTokenTestEnv.FakeRedis redis;

    private RequestAuthenticator authenticator;

    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        redis = SaTokenTestEnv.enter();
        AuthWhitelistProperties whitelist = new AuthWhitelistProperties();
        whitelist.setWhites(List.of("/auth/login", "/auth/binding/*", "/resource/sse/**"));
        authenticator = new RequestAuthenticator(whitelist);
        request = new MockHttpServletRequest("GET", "/system/user/list");
        request.setRemoteAddr("10.0.0.5");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @AfterEach
    void tearDown() {
        redis.close();
        RequestContextHolder.resetRequestAttributes();
    }

    private static void login(String accessPath, String ipWhitelist) {
        LoginUser user = new LoginUser();
        user.setUserId(5L);
        user.setUserType("sys_user");
        SaLoginParameter parameter = new SaLoginParameter();
        parameter.setExtra(LoginHelper.CLIENT_KEY, CLIENT_ID);
        parameter.setExtra(LoginHelper.CLIENT_ACCESS_PATH_KEY, accessPath);
        parameter.setExtra(LoginHelper.CLIENT_IP_WHITELIST_KEY, ipWhitelist);
        LoginHelper.login(user, parameter);
    }

    @Test
    @DisplayName("白名单按完整路径匹配，支持通配符；白名单中的路径未登录也通过")
    void whitelist() {
        assertThat(authenticator.isWhitelisted("/auth/login")).isTrue();
        assertThat(authenticator.isWhitelisted("/auth/binding/gitee")).isTrue();
        assertThat(authenticator.isWhitelisted("/auth/binding/gitee/extra")).isFalse();
        assertThat(authenticator.isWhitelisted("/resource/sse/a/b")).isTrue();
        assertThat(authenticator.isWhitelisted("/login")).isFalse();
        assertThatCode(() -> authenticator.authenticate(request, "/auth/login")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("不是规范写法的路径不匹配白名单：借 ..、路径参数、编码字符拼出的白名单路径仍要登录")
    void whitelistRequiresCanonicalPath() {
        for (String path : new String[]{"/auth/login/../../system/user/list", "/resource/sse/../../system/user/list",
            "/auth/login;x", "/auth/%6Cogin", "/auth//login", "/auth/./login", "/auth/login/.."}) {
            assertThat(authenticator.isWhitelisted(path)).as(path).isFalse();
            assertThatThrownBy(() -> authenticator.authenticate(request, path)).as(path).isInstanceOf(NotLoginException.class);
        }
    }

    @Test
    @DisplayName("规范写法的判断")
    void canonicalPath() {
        assertThat(RequestAuthenticator.isCanonicalPath("/system/user/list")).isTrue();
        assertThat(RequestAuthenticator.isCanonicalPath("/")).isTrue();
        assertThat(RequestAuthenticator.isCanonicalPath("/.well-known/x")).isTrue();
        assertThat(RequestAuthenticator.isCanonicalPath("/a/b.json")).isTrue();
        for (String path : new String[]{null, "", "system/user", "/a/../b", "/a/./b", "/a/..", "/a//b", "/a;b", "/a%2Fb", "/a" + (char) 92 + "b"}) {
            assertThat(RequestAuthenticator.isCanonicalPath(path)).as(String.valueOf(path)).isFalse();
        }
    }

    @Test
    @DisplayName("不在白名单中且未登录时拒绝")
    void requiresLogin() {
        assertThatThrownBy(() -> authenticator.authenticate(request, "/system/user/list"))
            .isInstanceOf(NotLoginException.class);
    }

    @Test
    @DisplayName("请求头或参数中的客户端 ID 必须与令牌中的一致")
    void clientIdMustMatch() {
        login(null, null);
        assertThatThrownBy(() -> authenticator.authenticate(request, "/system/user/list"))
            .isInstanceOf(NotLoginException.class)
            .hasMessageContaining("客户端ID与Token不匹配")
            .satisfies(e -> assertThat(e.getMessage()).doesNotContain(StpUtil.getTokenValue()));

        request.addHeader(LoginHelper.CLIENT_KEY, "other-client");
        assertThatThrownBy(() -> authenticator.authenticate(request, "/system/user/list"))
            .isInstanceOf(NotLoginException.class);

        MockHttpServletRequest withParam = new MockHttpServletRequest("GET", "/system/user/list");
        withParam.setParameter(LoginHelper.CLIENT_KEY, CLIENT_ID);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(withParam));
        assertThatCode(() -> authenticator.authenticate(withParam, "/system/user/list")).doesNotThrowAnyException();

        MockHttpServletRequest withHeader = new MockHttpServletRequest("GET", "/system/user/list");
        withHeader.addHeader(LoginHelper.CLIENT_KEY, CLIENT_ID);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(withHeader));
        assertThatCode(() -> authenticator.authenticate(withHeader, "/system/user/list")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("客户端配置了可访问路径时，其他路径拒绝（规则可用逗号、分号、换行分隔）")
    void accessPath() {
        login("/system/**; /monitor/online/*\n/auth/logout", null);
        request.addHeader(LoginHelper.CLIENT_KEY, CLIENT_ID);

        assertThatCode(() -> authenticator.authenticate(request, "/system/user/list")).doesNotThrowAnyException();
        assertThatCode(() -> authenticator.authenticate(request, "/monitor/online/list")).doesNotThrowAnyException();
        assertThatCode(() -> authenticator.authenticate(request, "/auth/logout")).doesNotThrowAnyException();
        assertThatThrownBy(() -> authenticator.authenticate(request, "/resource/oss/list"))
            .isInstanceOf(NotPermissionException.class)
            .hasMessageContaining("未授权访问该接口路径");
        // 借 .. 先匹配可访问路径、再由 Web 容器解析到其他接口的写法同样拒绝
        assertThatThrownBy(() -> authenticator.authenticate(request, "/system/../resource/oss/list"))
            .isInstanceOf(NotPermissionException.class);
    }

    @Test
    @DisplayName("客户端配置了 IP 白名单时，来源 IP 不在其中则拒绝")
    void ipWhitelist() {
        login(null, "192.168.1.0/24, 10.0.0.5");
        request.addHeader(LoginHelper.CLIENT_KEY, CLIENT_ID);
        assertThatCode(() -> authenticator.authenticate(request, "/system/user/list")).doesNotThrowAnyException();

        MockHttpServletRequest other = new MockHttpServletRequest("GET", "/system/user/list");
        other.setRemoteAddr("10.0.0.6");
        other.addHeader(LoginHelper.CLIENT_KEY, CLIENT_ID);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(other));
        assertThatThrownBy(() -> authenticator.authenticate(other, "/system/user/list"))
            .isInstanceOf(NotPermissionException.class)
            .hasMessageContaining("IP不在白名单内");

        MockHttpServletRequest inRange = new MockHttpServletRequest("GET", "/system/user/list");
        inRange.setRemoteAddr("192.168.1.77");
        inRange.addHeader(LoginHelper.CLIENT_KEY, CLIENT_ID);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(inRange));
        assertThatCode(() -> authenticator.authenticate(inRange, "/system/user/list")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("还原完整路径：网关去掉的前缀补回；已带前缀、没有前缀或前缀不合法时原样返回")
    void fullPath() {
        assertThat(RequestAuthenticator.fullPath("/user/list", "/system")).isEqualTo("/system/user/list");
        assertThat(RequestAuthenticator.fullPath("/user/list", "/system/")).isEqualTo("/system/user/list");
        assertThat(RequestAuthenticator.fullPath("user/list", "/system")).isEqualTo("/system/user/list");
        assertThat(RequestAuthenticator.fullPath("/system/user/list", "/system")).isEqualTo("/system/user/list");
        assertThat(RequestAuthenticator.fullPath("/system", "/system")).isEqualTo("/system");
        // 只是前缀相同的其他路径仍需补前缀
        assertThat(RequestAuthenticator.fullPath("/systemx/a", "/system")).isEqualTo("/system/systemx/a");
        assertThat(RequestAuthenticator.fullPath("/user/list", null)).isEqualTo("/user/list");
        assertThat(RequestAuthenticator.fullPath("/user/list", " ")).isEqualTo("/user/list");
        assertThat(RequestAuthenticator.fullPath("/user/list", "system")).isEqualTo("/user/list");
    }

    @Nested
    @DisplayName("其他登录域：路径归属该域时按域校验，与后台令牌互相隔离")
    class AuthDomains {

        private static final String DOMAIN_TYPE = "sample-member";

        private AuthDomainRegistry registry;

        private AuthDomainStpLogics domainLogics;

        private RequestAuthenticator domainAuthenticator;

        @BeforeEach
        void setUpDomains() throws IOException {
            // 测试类路径上有 sample-member 的声明（src/test/resources/META-INF/tuoyu/auth-domains）
            registry = new AuthDomainRegistry(new PathMatchingResourcePatternResolver(), StpUtil.TYPE);
            domainLogics = new AuthDomainStpLogics(StpUtil.stpLogic);
            AuthWhitelistProperties whitelist = new AuthWhitelistProperties();
            whitelist.setWhites(List.of("/auth/login"));
            domainAuthenticator = new RequestAuthenticator(whitelist, registry, domainLogics);
        }

        private void domainLogin() {
            domainLogics.get(DOMAIN_TYPE).login("member-1");
        }

        @Test
        @DisplayName("域令牌访问域内路径通过；未登录时按该域拒绝")
        void domainTokenWorksForDomainPath() {
            request.setRequestURI("/sample-member/orders");
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

            assertThatThrownBy(() -> domainAuthenticator.authenticate(request, "/sample-member/orders"))
                .isInstanceOf(NotLoginException.class)
                .extracting(e -> ((NotLoginException) e).getLoginType()).isEqualTo(DOMAIN_TYPE);

            domainLogin();
            assertThatCode(() -> domainAuthenticator.authenticate(request, "/sample-member/orders"))
                .doesNotThrowAnyException();
            assertThat(AuthDomainContext.type()).isEqualTo(DOMAIN_TYPE);
            assertThat(AuthDomainContext.loginId()).isEqualTo("member-1");
        }

        @Test
        @DisplayName("后台令牌访问域内路径被拒，域令牌访问后台路径被拒：两个域互不相通")
        void tokensAreIsolatedAcrossDomains() {
            // 后台登录（带 clientid），访问域内路径：域未登录，拒绝
            login(null, null);
            request.setRequestURI("/sample-member/orders");
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
            request.addHeader(LoginHelper.CLIENT_KEY, CLIENT_ID);
            assertThatThrownBy(() -> domainAuthenticator.authenticate(request, "/sample-member/orders"))
                .isInstanceOf(NotLoginException.class)
                .extracting(e -> ((NotLoginException) e).getLoginType()).isEqualTo(DOMAIN_TYPE);

            // 域登录，访问后台路径（不在后台白名单）：后台未登录，拒绝
            AuthDomainContext.clear();
            domainLogin();
            MockHttpServletRequest adminRequest = new MockHttpServletRequest("GET", "/system/user/list");
            adminRequest.setRemoteAddr("10.0.0.5");
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(adminRequest));
            assertThatThrownBy(() -> domainAuthenticator.authenticate(adminRequest, "/system/user/list"))
                .isInstanceOf(NotLoginException.class)
                .extracting(e -> ((NotLoginException) e).getLoginType()).isEqualTo(StpUtil.TYPE);
        }

        @Test
        @DisplayName("域声明 ignores 中的路径免登录；后台白名单不影响域路径")
        void domainIgnoresAreLoginFree() {
            request.setRequestURI("/sample-member/sessions/wechat");
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
            assertThatCode(() -> domainAuthenticator.authenticate(request, "/sample-member/sessions/wechat"))
                .doesNotThrowAnyException();

            // 后台白名单里没有 /sample-member/**：同一未登录请求走后台校验（解析不到域时）仍被拒
            assertThatThrownBy(() -> authenticator.authenticate(request, "/sample-member/orders"))
                .isInstanceOf(NotLoginException.class);
        }

        @Test
        @DisplayName("网关带来的本域声明摘要与本服务不一致时，域内路径拒绝，后台路径不受影响")
        void digestMismatchBlocksDomainPathsOnly() {
            request.setRequestURI("/sample-member/orders");
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
            // 头里没有本域条目（网关不认识该域）与本域摘要不同，都按不一致拒绝
            assertThatThrownBy(() -> domainAuthenticator.authenticate(request, "/sample-member/orders", "other-domain=abc", true))
                .isInstanceOf(NotLoginException.class)
                .extracting(e -> ((NotLoginException) e).getLoginType()).isEqualTo(DOMAIN_TYPE);
            String digest = registry.digestOf(DOMAIN_TYPE);
            assertThatThrownBy(() -> domainAuthenticator.authenticate(request, "/sample-member/orders", "other-domain=abc," + DOMAIN_TYPE + "=" + "wrong", true))
                .isInstanceOf(NotLoginException.class);

            // 本域摘要一致时通过（即使网关还带了本服务没有的其他域）
            domainLogin();
            assertThatCode(() -> domainAuthenticator.authenticate(
                request, "/sample-member/orders", "other-domain=abc," + DOMAIN_TYPE + "=" + digest, true))
                .doesNotThrowAnyException();

            // 后台路径不受声明摘要影响（两边都不依赖声明）
            login(null, null);
            request.addHeader(LoginHelper.CLIENT_KEY, CLIENT_ID);
            assertThatCode(() -> domainAuthenticator.authenticate(request, "/system/user/list", "anything", true))
                .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("可信租户解析与绑定：解析出的租户写入域上下文并经 binder 建立租户上下文")
        void tenantResolutionAndBinding() throws Exception {
            org.tuoyu.common.core.context.AuthDomainTenantResolver resolver = mock(org.tuoyu.common.core.context.AuthDomainTenantResolver.class);
            org.tuoyu.common.core.context.AuthDomainTenantBinder binder = mock(org.tuoyu.common.core.context.AuthDomainTenantBinder.class);
            java.util.concurrent.atomic.AtomicReference<String> bound = new java.util.concurrent.atomic.AtomicReference<>();
            org.mockito.Mockito.when(resolver.tenantId(org.mockito.Mockito.eq(DOMAIN_TYPE), org.mockito.Mockito.any()))
                .thenReturn("tenant-1");
            org.mockito.Mockito.when(binder.bind(org.mockito.Mockito.any())).thenAnswer(inv -> {
                bound.set("tenant-1");
                return new AutoCloseable() {
                    @Override
                    public void close() {
                        bound.set(null);
                    }
                };
            });
            RequestAuthenticator withTenant = new RequestAuthenticator(whitelist(), registry, domainLogics, java.util.List.of(resolver), binder);

            request.setRequestURI("/sample-member/orders");
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
            domainLogin();
            withTenant.authenticate(request, "/sample-member/orders");

            assertThat(org.tuoyu.common.satoken.domain.AuthDomainContext.tenantId()).isEqualTo("tenant-1");
            assertThat(bound.get()).isEqualTo("tenant-1");
            // 请求结束清理时关闭租户上下文
            org.tuoyu.common.satoken.domain.AuthDomainContext.clear();
            assertThat(bound.get()).isNull();
        }

        private AuthWhitelistProperties whitelist() {
            AuthWhitelistProperties properties = new AuthWhitelistProperties();
            properties.setWhites(List.of("/auth/login"));
            return properties;
        }

    }

}
