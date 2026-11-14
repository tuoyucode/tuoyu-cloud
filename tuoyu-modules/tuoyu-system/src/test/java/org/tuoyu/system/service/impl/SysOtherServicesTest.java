package org.tuoyu.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.tuoyu.common.core.constant.SystemConstants;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.mybatis.core.page.PageParam;
import org.tuoyu.system.api.model.RoleDTO;
import org.tuoyu.system.domain.SysNotice;
import org.tuoyu.system.domain.SysTenantPackage;
import org.tuoyu.system.domain.SysTenantPackageMenu;
import org.tuoyu.system.domain.SysUser;
import org.tuoyu.system.domain.bo.SysNoticeBo;
import org.tuoyu.system.domain.bo.SysTenantPackageBo;
import org.tuoyu.system.domain.vo.SysTenantPackageVo;
import org.tuoyu.system.mapper.SysNoticeMapper;
import org.tuoyu.system.mapper.SysTenantMapper;
import org.tuoyu.system.mapper.SysTenantPackageMapper;
import org.tuoyu.system.mapper.SysTenantPackageMenuMapper;
import org.tuoyu.system.mapper.SysUserMapper;
import org.tuoyu.system.service.ISysMenuService;
import org.tuoyu.system.service.ISysRoleService;
import org.tuoyu.system.service.ISysTenantService;
import org.tuoyu.system.support.SystemTestSupport;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("套餐、通知、权限：业务规则")
class SysOtherServicesTest {

    static {
        SystemTestSupport.init();
    }

    @Nested
    @DisplayName("租户套餐")
    class Packages {

        private final SysTenantPackageMapper packageMapper = SystemTestSupport.mapper(SysTenantPackageMapper.class);
        private final SysTenantPackageMenuMapper packageMenuMapper = SystemTestSupport.mapper(SysTenantPackageMenuMapper.class);
        private final SysTenantMapper tenantMapper = SystemTestSupport.mapper(SysTenantMapper.class);
        private final ISysTenantService tenantService = mock(ISysTenantService.class);
        private final SysTenantPackageServiceImpl service = new SysTenantPackageServiceImpl(packageMapper,
            packageMenuMapper, tenantMapper, tenantService);

        @Test
        @DisplayName("新增：默认正常状态，菜单去重后写入")
        void insert() {
            when(packageMapper.insert(any(SysTenantPackage.class))).thenAnswer(inv -> {
                inv.<SysTenantPackage>getArgument(0).setPackageId(7L);
                return 1;
            });
            SysTenantPackageBo bo = new SysTenantPackageBo();
            bo.setPackageName("基础版");
            bo.setMenuIds(new Long[]{10L, 10L, 11L});

            service.insertPackage(bo);

            ArgumentCaptor<SysTenantPackage> saved = ArgumentCaptor.forClass(SysTenantPackage.class);
            verify(packageMapper).insert(saved.capture());
            assertEquals(SystemConstants.NORMAL, saved.getValue().getStatus());
            ArgumentCaptor<Collection<SysTenantPackageMenu>> menus = ArgumentCaptor.captor();
            verify(packageMenuMapper).insert(menus.capture());
            assertThat(menus.getValue()).extracting(SysTenantPackageMenu::getMenuId).containsExactly(10L, 11L);
            assertThat(menus.getValue()).allMatch(m -> m.getPackageId() == 7L);
        }

        @Test
        @DisplayName("修改：套餐不存在时拒绝；修改后同步使用该套餐的租户")
        void update() {
            SysTenantPackageBo bo = new SysTenantPackageBo();
            bo.setPackageId(7L);
            bo.setMenuIds(new Long[0]);
            assertThrows(ServiceException.class, () -> service.updatePackage(bo));

            when(packageMapper.selectById(7L)).thenReturn(new SysTenantPackage());
            when(tenantService.selectTenantIdsByPackage(7L)).thenReturn(List.of("acme", "beta"));
            service.updatePackage(bo);
            verify(packageMenuMapper).delete(any());
            verify(packageMenuMapper, never()).insert(anyCollection());
            verify(tenantService).syncPackage("acme");
            verify(tenantService).syncPackage("beta");
        }

        @Test
        @DisplayName("删除：仍有租户使用时拒绝")
        void delete() {
            when(tenantMapper.exists(any())).thenReturn(true);
            assertThrows(ServiceException.class, () -> service.deleteByIds(List.of(7L)));
            verify(packageMapper, never()).deleteByIds(any());

            when(tenantMapper.exists(any())).thenReturn(false);
            service.deleteByIds(List.of(7L));
            verify(packageMenuMapper).delete(any());
            verify(packageMapper).deleteByIds(List.of(7L));
        }

        @Test
        @DisplayName("查询：详情带出菜单，分页与下拉")
        void queries() {
            SysTenantPackage pkg = new SysTenantPackage();
            pkg.setPackageId(7L);
            pkg.setPackageName("基础版");
            when(packageMapper.selectById(7L)).thenReturn(pkg);
            when(packageMenuMapper.selectObjs(any())).thenReturn(List.of(10L));
            SysTenantPackageVo vo = service.selectById(7L);
            assertEquals(List.of(10L), vo.getMenuIds());
            assertNull(service.selectById(8L));

            when(packageMapper.selectList(any(IPage.class), any())).thenReturn(List.of(pkg));
            assertEquals(1, service.selectPageList(new SysTenantPackageBo(), new PageParam()).getItems().size());
            when(packageMapper.selectList(any(Wrapper.class))).thenReturn(List.of(pkg));
            assertEquals(1, service.selectOptions().size());
        }
    }

    @Nested
    @DisplayName("通知公告")
    class Notices {

        private final SysNoticeMapper noticeMapper = SystemTestSupport.mapper(SysNoticeMapper.class);
        private final SysUserMapper userMapper = SystemTestSupport.mapper(SysUserMapper.class);
        private final SysNoticeServiceImpl service = new SysNoticeServiceImpl(noticeMapper, userMapper);

        @Test
        @DisplayName("按创建人用户名查询时转换为用户 ID")
        void queryByCreator() {
            SysUser user = new SysUser();
            user.setUserId(100L);
            when(userMapper.selectOne(any(), anyBoolean())).thenReturn(user);
            when(noticeMapper.selectList(any(Wrapper.class))).thenReturn(List.of(new SysNotice()));
            SysNoticeBo bo = new SysNoticeBo();
            bo.setCreateByName("alice");
            bo.setNoticeTitle("维护");

            assertEquals(1, service.selectNoticeList(bo).size());

            ArgumentCaptor<Wrapper> wrapper = ArgumentCaptor.forClass(Wrapper.class);
            verify(noticeMapper).selectList(wrapper.capture());
            assertThat(wrapper.getValue().getSqlSegment()).contains("create_by =").contains("notice_title LIKE");
            assertThat(((com.baomidou.mybatisplus.core.conditions.AbstractWrapper<?, ?, ?>) wrapper.getValue()).getParamNameValuePairs()).containsValue(100L);
        }

        @Test
        @DisplayName("分页、详情、增删改")
        void crud() {
            when(noticeMapper.selectList(any(IPage.class), any())).thenReturn(List.of(new SysNotice()));
            assertEquals(1, service.selectPageNoticeList(new SysNoticeBo(), new PageParam()).getItems().size());
            SysNotice notice = new SysNotice();
            notice.setNoticeTitle("标题");
            when(noticeMapper.selectById(1L)).thenReturn(notice);
            assertEquals("标题", service.selectNoticeById(1L).getNoticeTitle());

            when(noticeMapper.insert(any(SysNotice.class))).thenAnswer(inv -> {
                inv.<SysNotice>getArgument(0).setNoticeId(9L);
                return 1;
            });
            SysNoticeBo bo = new SysNoticeBo();
            bo.setNoticeTitle("新通知");
            assertDoesNotThrow(() -> service.insertNotice(bo));
            assertEquals(9L, bo.getNoticeId());
            when(noticeMapper.updateById(any(SysNotice.class))).thenReturn(1);
            assertDoesNotThrow(() -> service.updateNotice(bo));
            when(noticeMapper.deleteById(9L)).thenReturn(1);
            assertDoesNotThrow(() -> service.deleteNoticeById(9L));
            when(noticeMapper.deleteByIds(List.of(9L))).thenReturn(1);
            assertDoesNotThrow(() -> service.deleteNoticeByIds(new Long[]{9L}));
        }
    }

    @Nested
    @DisplayName("权限")
    class Permissions {

        private final ISysRoleService roleService = mock(ISysRoleService.class);
        private final ISysMenuService menuService = mock(ISysMenuService.class);
        private final SysPermissionServiceImpl service = new SysPermissionServiceImpl(roleService, menuService);

        @Test
        @DisplayName("超级管理员拥有全部权限，其他用户按角色与菜单")
        void permissions() {
            Long admin = SystemConstants.SUPER_ADMIN_USER_ID;
            assertEquals(Set.of(SystemConstants.SUPER_ADMIN_ROLE_KEY), service.getRolePermission(admin));
            assertEquals(Set.of("*:*:*"), service.getMenuPermission(admin));
            verify(roleService, never()).selectRolePermissionByUserId(any());

            when(roleService.selectRolePermissionByUserId(100L)).thenReturn(Set.of("common"));
            when(menuService.selectMenuPermsByUserId(100L)).thenReturn(Set.of("system:user:list"));
            assertEquals(Set.of("common"), service.getRolePermission(100L));
            assertEquals(Set.of("system:user:list"), service.getMenuPermission(100L));
        }

        @Test
        @DisplayName("数据权限的角色映射：按权限码汇总角色")
        void dataScopeRoleMap() {
            assertTrue(service.getDataScopeRoleMap(List.of()).isEmpty());
            RoleDTO r1 = new RoleDTO();
            r1.setRoleId(1L);
            RoleDTO r2 = new RoleDTO();
            r2.setRoleId(2L);
            when(menuService.selectMenuPermsByRoleIds(List.of(1L, 2L))).thenReturn(Map.of(
                1L, new LinkedHashSet<>(List.of("system:user:list")),
                2L, new LinkedHashSet<>(List.of("system:user:list", "system:role:list"))));

            Map<String, List<Long>> map = service.getDataScopeRoleMap(List.of(r1, r2));

            assertThat(map.get("system:user:list")).containsExactlyInAnyOrder(1L, 2L);
            assertEquals(List.of(2L), map.get("system:role:list"));
        }

    }
}
