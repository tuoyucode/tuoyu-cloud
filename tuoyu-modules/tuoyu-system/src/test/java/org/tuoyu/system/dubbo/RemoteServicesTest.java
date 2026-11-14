package org.tuoyu.system.dubbo;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.tuoyu.system.domain.vo.SysTenantVo;
import org.tuoyu.system.service.ISysPermissionService;
import org.tuoyu.system.service.ISysTenantService;
import org.tuoyu.system.support.SystemTestSupport;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("跨模块接口的系统模块实现")
class RemoteServicesTest {

    static {
        SystemTestSupport.init();
    }

    private final ISysPermissionService permissionService = mock(ISysPermissionService.class);

    @Test
    @DisplayName("权限、租户：转换后转发")
    void simpleDelegates() {
        when(permissionService.getRolePermission(1L)).thenReturn(Set.of("r"));
        when(permissionService.getMenuPermission(1L)).thenReturn(Set.of("m"));
        RemotePermissionServiceImpl remotePermission = new RemotePermissionServiceImpl(permissionService);
        assertEquals(Set.of("r"), remotePermission.getRolePermission(1L));
        assertEquals(Set.of("m"), remotePermission.getMenuPermission(1L));

        ISysTenantService tenantService = mock(ISysTenantService.class);
        SysTenantVo tenant = new SysTenantVo();
        tenant.setTenantId("acme");
        tenant.setTenantName("Acme");
        tenant.setExpireTime(LocalDateTime.now());
        when(tenantService.selectById("acme")).thenReturn(tenant);
        when(tenantService.selectLoginTenants(null)).thenReturn(List.of(tenant));
        when(tenantService.selectActiveTenantIds()).thenReturn(List.of("acme"));
        RemoteTenantServiceImpl remoteTenant = new RemoteTenantServiceImpl(tenantService);
        assertEquals("Acme", remoteTenant.queryById("acme").getTenantName());
        assertNull(remoteTenant.queryById("none"));
        assertEquals("acme", remoteTenant.queryLoginTenants(null).get(0).getTenantId());
        assertEquals(List.of("acme"), remoteTenant.selectActiveTenantIds());
    }
}
