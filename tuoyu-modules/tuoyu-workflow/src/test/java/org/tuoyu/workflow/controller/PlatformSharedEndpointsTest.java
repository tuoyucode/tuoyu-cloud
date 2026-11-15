package org.tuoyu.workflow.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaCheckRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.tuoyu.common.core.constant.SystemConstants;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 流程分类与流程表达式是平台共享的数据（表中没有租户）：新增、修改、删除只允许超级管理员（与菜单管理相同，
 * 在原有权限码之外再要求超级管理员角色）；读取不变。
 */
@DisplayName("流程分类、流程表达式：写操作只允许超级管理员")
class PlatformSharedEndpointsTest {

    static Stream<Arguments> writes() {
        return Stream.of(
            Arguments.of(FlwCategoryController.class, "add", "workflow:category:add"),
            Arguments.of(FlwCategoryController.class, "edit", "workflow:category:edit"),
            Arguments.of(FlwCategoryController.class, "remove", "workflow:category:remove"),
            Arguments.of(FlwSpelController.class, "add", "workflow:spel:add"),
            Arguments.of(FlwSpelController.class, "edit", "workflow:spel:edit"),
            Arguments.of(FlwSpelController.class, "remove", "workflow:spel:remove"));
    }

    static Stream<Arguments> reads() {
        return Stream.of(
            Arguments.of(FlwCategoryController.class, "list"),
            Arguments.of(FlwCategoryController.class, "export"),
            Arguments.of(FlwCategoryController.class, "getInfo"),
            Arguments.of(FlwCategoryController.class, "categoryTree"),
            Arguments.of(FlwSpelController.class, "list"),
            Arguments.of(FlwSpelController.class, "getInfo"));
    }

    private static Method method(Class<?> controller, String name) {
        return Arrays.stream(controller.getDeclaredMethods())
            .filter(m -> m.getName().equals(name))
            .findFirst().orElseThrow();
    }

    @ParameterizedTest(name = "{0}.{1}")
    @MethodSource("writes")
    @DisplayName("写操作：超级管理员角色 + 原有权限码")
    void writesRequireSuperAdmin(Class<?> controller, String name, String permission) {
        Method method = method(controller, name);
        SaCheckRole role = method.getAnnotation(SaCheckRole.class);
        assertThat(role).as("缺少 @SaCheckRole").isNotNull();
        assertThat(role.value()).containsExactly(SystemConstants.SUPER_ADMIN_ROLE_KEY);
        assertThat(method.getAnnotation(SaCheckPermission.class).value()).containsExactly(permission);
    }

    @ParameterizedTest(name = "{0}.{1}")
    @MethodSource("reads")
    @DisplayName("读取：不要求超级管理员")
    void readsUnchanged(Class<?> controller, String name) {
        assertThat(method(controller, name).getAnnotation(SaCheckRole.class)).isNull();
    }

}
