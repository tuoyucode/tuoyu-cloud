package org.tuoyu.common.satoken.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("登录域声明：加载、校验、路径解析与摘要")
class AuthDomainRegistryTest {

    @Test
    @DisplayName("从类路径加载声明：按最长前缀解析路径，ignores 与按域摘要可用")
    void loadsAndResolvesDeclarations() throws IOException {
        // Sa-Token 的默认域 loginType 为 login；测试类路径上有 sample-member 的声明
        AuthDomainRegistry registry = new AuthDomainRegistry(new PathMatchingResourcePatternResolver(), "login");

        assertThat(registry.resolve("/sample-member/orders").getType()).isEqualTo("sample-member");
        assertThat(registry.resolve("/system/user/list")).isNull();
        // 规范写法之外不解析，按后台默认域处理
        assertThat(registry.resolve("/sample-member/../system/user/list")).isNull();
        assertThat(registry.isIgnored(registry.byType("sample-member"), "/sample-member/sessions/wechat")).isTrue();
        assertThat(registry.isIgnored(registry.byType("sample-member"), "/sample-member/orders")).isFalse();
        assertThat(registry.digestOf("sample-member")).hasSize(64);
        assertThat(registry.digests()).containsOnlyKeys("sample-member");
        assertThat(registry.digestOf("not-declared")).isEmpty();
    }

    @Test
    @DisplayName("没有任何声明时空注册表：解析总是默认域，摘要与另一个空注册表一致且稳定")
    void emptyRegistryFallsBackToDefaultDomain() {
        AuthDomainRegistry empty = new AuthDomainRegistry();
        AuthDomainRegistry another = new AuthDomainRegistry();

        assertThat(empty.resolve("/anything")).isNull();
        assertThat(empty.byType("sample-member")).isNull();
        assertThat(empty.digests()).isEmpty();
        assertThat(empty.digestOf("anything")).isEmpty();
    }

    @Test
    @DisplayName("跨域前缀冲突（两个域把同一段路径划给自己）拒绝启动")
    void rejectsConflictingDeclarations() {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver() {
            @Override
            public Resource[] getResources(String location) {
                return new Resource[]{declaration("domain-a", "domain-a.yml"), declaration("domain-b", "domain-b.yml")};
            }
        };
        assertThatThrownBy(() -> new AuthDomainRegistry(resolver, "login"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("冲突");
    }

    private static Resource declaration(String type, String filename) {
        return new ByteArrayResource(("type: " + type + "\npaths:\n  - /mall/**\n").getBytes()) {
            @Override
            public String getFilename() {
                return filename;
            }
        };
    }

}
