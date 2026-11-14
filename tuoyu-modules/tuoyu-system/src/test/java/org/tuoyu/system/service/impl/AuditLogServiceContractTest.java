package org.tuoyu.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.tuoyu.common.mybatis.core.page.PageParam;
import org.tuoyu.system.domain.SysLoginInfo;
import org.tuoyu.system.domain.SysOperLog;
import org.tuoyu.system.domain.bo.SysLoginInfoBo;
import org.tuoyu.system.domain.bo.SysOperLogBo;
import org.tuoyu.system.mapper.SysLoginInfoMapper;
import org.tuoyu.system.mapper.SysOperLogMapper;
import org.tuoyu.system.support.SystemTestSupport;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 操作日志与登录日志服务的行为契约
 */
@DisplayName("日志服务契约")
class AuditLogServiceContractTest {

    static {
        SystemTestSupport.init();
    }

    private static PageParam sorted(String sort) {
        PageParam page = new PageParam();
        page.setSort(List.of(sort));
        return page;
    }

    @Nested
    @DisplayName("操作日志")
    class OperLogs {

        private final SysOperLogMapper mapper = SystemTestSupport.mapper(SysOperLogMapper.class);
        private final SysOperLogServiceImpl service = new SysOperLogServiceImpl(mapper);

        @Test
        @DisplayName("分页条件；未指定排序时按 ID 倒序，指定排序时不加默认排序")
        void page() {
            SysOperLogBo query = new SysOperLogBo();
            query.setOperIp("10.0");
            query.setTitle("用户");
            query.setBusinessType(2);
            query.setBusinessTypes(new Integer[]{1, 3});
            query.setStatus(0);
            query.setOperName("adm");
            query.setUserId(1L);
            query.setDeptId(103L);
            query.setClientKey("pc");
            query.setDeviceType("pc");
            query.setBrowser("Chrome");
            query.setOs("Win");
            query.setParams(Map.of("beginTime", "2026-01-01 00:00:00", "endTime", "2026-12-31 23:59:59"));
            service.selectPageOperLogList(query, new PageParam());
            service.selectPageOperLogList(new SysOperLogBo(), sorted("operTime,asc"));
            ArgumentCaptor<Wrapper> wrapper = ArgumentCaptor.forClass(Wrapper.class);
            verify(mapper, org.mockito.Mockito.times(2)).selectList(any(IPage.class), wrapper.capture());
            String sql = wrapper.getAllValues().get(0).getSqlSegment();
            assertThat(sql).contains("oper_ip LIKE").contains("title LIKE").contains("business_type =")
                .contains("business_type IN").contains("status =").contains("oper_name LIKE").contains("user_id =")
                .contains("dept_id =").contains("client_key =").contains("device_type =").contains("browser LIKE")
                .contains("os LIKE").contains("oper_time BETWEEN").contains("ORDER BY oper_id DESC");
            assertThat(wrapper.getAllValues().get(1).getSqlSegment()).doesNotContain("ORDER BY");
        }

        @Test
        @DisplayName("业务类型为 0（其它）或为空时不按单个业务类型过滤")
        void businessTypeZero() {
            SysOperLogBo query = new SysOperLogBo();
            query.setBusinessType(0);
            service.selectOperLogList(query);
            ArgumentCaptor<Wrapper> wrapper = ArgumentCaptor.forClass(Wrapper.class);
            verify(mapper).selectList(wrapper.capture());
            assertThat(wrapper.getValue().getSqlSegment()).doesNotContain("business_type").contains("ORDER BY oper_id DESC");
        }

        @Test
        @DisplayName("写入：没有操作时间时取当前时间")
        void insertNow() {
            SysOperLogBo bo = new SysOperLogBo();
            bo.setTitle("用户管理");
            service.insertOperlog(bo);
            ArgumentCaptor<SysOperLog> saved = ArgumentCaptor.forClass(SysOperLog.class);
            verify(mapper).insert(saved.capture());
            assertEquals("用户管理", saved.getValue().getTitle());
            assertNotNull(saved.getValue().getOperTime());
        }

        @Test
        @DisplayName("写入：保留事件中的操作时间（日志异步写入，晚于操作发生）")
        void insertKeepsTime() {
            LocalDateTime happened = LocalDateTime.of(2026, 1, 2, 3, 4, 5);
            SysOperLogBo bo = new SysOperLogBo();
            bo.setOperTime(happened);
            service.insertOperlog(bo);
            ArgumentCaptor<SysOperLog> saved = ArgumentCaptor.forClass(SysOperLog.class);
            verify(mapper).insert(saved.capture());
            assertEquals(happened, saved.getValue().getOperTime());
        }

        @Test
        @DisplayName("删除不存在的记录时报错；清空；统计")
        void deleteCleanCount() {
            when(mapper.deleteByIds(anyList())).thenReturn(0);
            assertThatThrownBy(() -> service.deleteOperLogByIds(new Long[]{1L})).hasMessage("删除操作日志失败，记录不存在");
            service.cleanOperLog();
            verify(mapper).delete(any());
            service.countOperLogList(new SysOperLogBo());
        }
    }

    @Nested
    @DisplayName("登录日志")
    class LoginInfos {

        private final SysLoginInfoMapper mapper = SystemTestSupport.mapper(SysLoginInfoMapper.class);
        private final SysLoginInfoServiceImpl service = new SysLoginInfoServiceImpl(mapper);

        @Test
        @DisplayName("分页条件；未指定排序时按 ID 倒序；导出列表总是按 ID 倒序")
        void page() {
            SysLoginInfoBo query = new SysLoginInfoBo();
            query.setIpaddr("10.");
            query.setStatus("0");
            query.setUserName("adm");
            query.setParams(Map.of("beginTime", "2026-01-01 00:00:00", "endTime", "2026-12-31 23:59:59"));
            service.selectPageLoginInfoList(query, new PageParam());
            ArgumentCaptor<Wrapper> wrapper = ArgumentCaptor.forClass(Wrapper.class);
            verify(mapper).selectList(any(IPage.class), wrapper.capture());
            assertThat(wrapper.getValue().getSqlSegment()).contains("ipaddr LIKE").contains("status =").contains("user_name LIKE")
                .contains("login_time BETWEEN").contains("ORDER BY info_id DESC");
            service.selectLoginInfoList(new SysLoginInfoBo());
            ArgumentCaptor<Wrapper> list = ArgumentCaptor.forClass(Wrapper.class);
            verify(mapper).selectList(list.capture());
            assertThat(list.getValue().getSqlSegment()).contains("ORDER BY info_id DESC");
            service.countLoginInfoList(new SysLoginInfoBo());
        }

        @Test
        @DisplayName("写入：保留事件中的登录时间，没有时取当前时间")
        void insertKeepsTime() {
            LocalDateTime happened = LocalDateTime.of(2026, 1, 2, 3, 4, 5);
            SysLoginInfoBo bo = new SysLoginInfoBo();
            bo.setUserName("admin");
            bo.setLoginTime(happened);
            service.insertLoginInfo(bo);
            SysLoginInfoBo now = new SysLoginInfoBo();
            service.insertLoginInfo(now);
            ArgumentCaptor<SysLoginInfo> saved = ArgumentCaptor.forClass(SysLoginInfo.class);
            verify(mapper, org.mockito.Mockito.times(2)).insert(saved.capture());
            assertEquals(happened, saved.getAllValues().get(0).getLoginTime());
            assertNotNull(saved.getAllValues().get(1).getLoginTime());
        }

        @Test
        @DisplayName("删除不存在的记录时报错；清空")
        void deleteClean() {
            when(mapper.deleteByIds(anyList())).thenReturn(0);
            assertThatThrownBy(() -> service.deleteLoginInfoByIds(new Long[]{1L})).hasMessage("删除登录日志失败，记录不存在");
            service.cleanLoginInfo();
            verify(mapper).delete(any());
        }
    }
}
