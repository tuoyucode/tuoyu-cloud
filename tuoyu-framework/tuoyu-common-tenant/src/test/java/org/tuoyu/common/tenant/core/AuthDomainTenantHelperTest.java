package org.tuoyu.common.tenant.core;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.tuoyu.common.core.context.AuthDomainTenantBinder;
import org.tuoyu.common.core.context.UserContextProvider;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("其他登录域的可信租户绑定：经 TenantHelper 建立租户上下文，关闭后恢复")
class AuthDomainTenantHelperTest {

    private final AuthDomainTenantBinder binder = new AuthDomainTenantHelper();

    @AfterEach
    void tearDown() {
        // 恢复为未开启多租户的上下文，避免影响其他测试
        install(false);
    }

    @Test
    @DisplayName("开启多租户时：绑定后当前租户生效，关闭后恢复为空")
    void bindsAndRestores() throws Exception {
        install(true);
        assertThat(TenantHelper.currentTenantId()).isNull();

        try (AutoCloseable scope = binder.bind("tenant-1")) {
            assertThat(TenantHelper.currentTenantId()).isEqualTo("tenant-1");
        }

        assertThat(TenantHelper.currentTenantId()).isNull();
    }

    @Test
    @DisplayName("开启多租户时：嵌套绑定内层覆盖外层，逐层关闭逐层恢复")
    void nestsLikeCodeBlocks() throws Exception {
        install(true);
        try (AutoCloseable outer = binder.bind("tenant-outer")) {
            assertThat(TenantHelper.currentTenantId()).isEqualTo("tenant-outer");
            try (AutoCloseable inner = binder.bind("tenant-inner")) {
                assertThat(TenantHelper.currentTenantId()).isEqualTo("tenant-inner");
            }
            assertThat(TenantHelper.currentTenantId()).isEqualTo("tenant-outer");
        }
        assertThat(TenantHelper.currentTenantId()).isNull();
    }

    @Test
    @DisplayName("未开启多租户时：绑定不产生租户上下文（关闭时没有额外开销）")
    void bindingIsNoopWhenDisabled() throws Exception {
        install(false);
        assertThat(TenantHelper.currentTenantId()).isNull();

        try (AutoCloseable scope = binder.bind("tenant-1")) {
            assertThat(TenantHelper.currentTenantId()).isNull();
        }

        assertThat(TenantHelper.currentTenantId()).isNull();
    }

    private static void install(boolean enabled) {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(enabled);
        new DefaultTenantContext(properties, new StaticListableBeanFactory().getBeanProvider(UserContextProvider.class), id -> null);
    }

}
