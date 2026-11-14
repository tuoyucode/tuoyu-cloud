package org.tuoyu.system.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.tuoyu.common.core.constant.SystemConstants;
import org.tuoyu.system.support.CurrentUserStub;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;

/**
 * 脱敏判断：返回 true 表示要脱敏
 */
@DisplayName("脱敏判断契约")
class SysSensitiveServiceContractTest {

    private final SysSensitiveServiceImpl service = new SysSensitiveServiceImpl();
    private final CurrentUserStub login = CurrentUserStub.install();
    private MockedStatic<StpUtil> stp;

    @BeforeEach
    void setUp() {
        stp = mockStatic(StpUtil.class);
    }

    @AfterEach
    void tearDown() {
        stp.close();
        login.close();
    }

    private void grants(boolean role, boolean perm) {
        stp.when(() -> StpUtil.hasRoleOr(any(String[].class))).thenReturn(role);
        stp.when(() -> StpUtil.hasPermissionOr(any(String[].class))).thenReturn(perm);
    }

    @Test
    @DisplayName("未登录一律脱敏")
    void notLoggedIn() {
        grants(true, true);
        assertTrue(service.isSensitive(new String[]{"r"}, new String[]{"p"}));
    }

    @Test
    @DisplayName("同时给出角色与权限：两者都满足才不脱敏")
    void both() {
        login.userId(7L);
        grants(true, true);
        assertFalse(service.isSensitive(new String[]{"r"}, new String[]{"p"}));
        grants(true, false);
        assertTrue(service.isSensitive(new String[]{"r"}, new String[]{"p"}));
        grants(false, true);
        assertTrue(service.isSensitive(new String[]{"r"}, new String[]{"p"}));
    }

    @Test
    @DisplayName("只给出其一：满足即不脱敏")
    void single() {
        login.userId(7L);
        grants(true, false);
        assertFalse(service.isSensitive(new String[]{"r"}, new String[0]));
        grants(false, true);
        assertFalse(service.isSensitive(null, new String[]{"p"}));
        grants(false, false);
        assertTrue(service.isSensitive(new String[]{"r"}, null));
    }

    @Test
    @DisplayName("都不满足（或都没给出）时只有超级管理员不脱敏")
    void superAdmin() {
        grants(false, false);
        login.userId(7L);
        assertTrue(service.isSensitive(null, null));
        login.userId(SystemConstants.SUPER_ADMIN_USER_ID);
        assertFalse(service.isSensitive(null, null));
        assertFalse(service.isSensitive(new String[]{"r"}, new String[]{"p"}));
    }
}
