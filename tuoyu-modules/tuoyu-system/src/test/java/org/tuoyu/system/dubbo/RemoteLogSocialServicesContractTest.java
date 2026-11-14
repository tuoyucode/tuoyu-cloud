package org.tuoyu.system.dubbo;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.scheduling.annotation.Async;
import org.tuoyu.system.api.domain.bo.RemoteLoginInfoBo;
import org.tuoyu.system.api.domain.bo.RemoteOperLogBo;
import org.tuoyu.system.api.domain.bo.RemoteSocialBo;
import org.tuoyu.system.api.domain.vo.RemoteSocialVo;
import org.tuoyu.system.domain.SysOperLog;
import org.tuoyu.system.domain.bo.SysLoginInfoBo;
import org.tuoyu.system.domain.bo.SysOperLogBo;
import org.tuoyu.system.domain.bo.SysSocialBo;
import org.tuoyu.system.domain.vo.SysSocialVo;
import org.tuoyu.system.service.ISysLoginInfoService;
import org.tuoyu.system.service.ISysOperLogService;
import org.tuoyu.system.mapper.SysOperLogMapper;
import org.tuoyu.system.service.ISysSocialService;
import org.tuoyu.system.service.impl.SysOperLogServiceImpl;
import org.tuoyu.system.support.SystemTestSupport;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 日志与第三方账号的跨模块接口实现
 */
@DisplayName("跨模块接口契约：日志、第三方账号")
class RemoteLogSocialServicesContractTest {

    static {
        SystemTestSupport.init();
    }

    @Test
    @DisplayName("保存操作日志与登录日志：异步执行，按同名字段转交日志服务")
    void logs() throws Exception {
        ISysOperLogService operLogService = mock(ISysOperLogService.class);
        ISysLoginInfoService loginInfoService = mock(ISysLoginInfoService.class);
        RemoteLogServiceImpl remote = new RemoteLogServiceImpl(operLogService, loginInfoService);
        LocalDateTime time = LocalDateTime.of(2026, 1, 2, 3, 4, 5);

        RemoteOperLogBo op = new RemoteOperLogBo();
        op.setTitle("用户管理");
        op.setBusinessType(1);
        op.setMethod("m()");
        op.setRequestMethod("POST");
        op.setOperatorType(1);
        op.setOperName("admin");
        op.setDeptName("研发部");
        op.setOperUrl("/system/user");
        op.setOperIp("10.0.0.1");
        op.setOperLocation("内网IP");
        op.setOperParam("{}");
        op.setJsonResult("{}");
        op.setStatus(0);
        op.setErrorMsg("");
        op.setOperTime(time);
        op.setCostTime(12L);
        remote.saveLog(op);
        ArgumentCaptor<SysOperLogBo> savedOp = ArgumentCaptor.forClass(SysOperLogBo.class);
        verify(operLogService).insertOperlog(savedOp.capture());
        SysOperLogBo o = savedOp.getValue();
        assertEquals("用户管理", o.getTitle());
        assertEquals(1, o.getBusinessType());
        assertEquals("m()", o.getMethod());
        assertEquals("POST", o.getRequestMethod());
        assertEquals(1, o.getOperatorType());
        assertEquals("admin", o.getOperName());
        assertEquals("研发部", o.getDeptName());
        assertEquals("/system/user", o.getOperUrl());
        assertEquals("10.0.0.1", o.getOperIp());
        assertEquals("内网IP", o.getOperLocation());
        assertEquals("{}", o.getOperParam());
        assertEquals("{}", o.getJsonResult());
        assertEquals(0, o.getStatus());
        assertEquals(time, o.getOperTime());
        assertEquals(12L, o.getCostTime());

        RemoteLoginInfoBo login = new RemoteLoginInfoBo();
        login.setUserName("admin");
        login.setClientKey("pc");
        login.setDeviceType("pc");
        login.setIpaddr("10.0.0.1");
        login.setLoginLocation("内网IP");
        login.setBrowser("Chrome");
        login.setOs("Windows");
        login.setStatus("0");
        login.setMsg("登录成功");
        remote.saveLoginInfo(login);
        ArgumentCaptor<SysLoginInfoBo> savedLogin = ArgumentCaptor.forClass(SysLoginInfoBo.class);
        verify(loginInfoService).insertLoginInfo(savedLogin.capture());
        SysLoginInfoBo l = savedLogin.getValue();
        assertEquals("admin", l.getUserName());
        assertEquals("pc", l.getClientKey());
        assertEquals("pc", l.getDeviceType());
        assertEquals("10.0.0.1", l.getIpaddr());
        assertEquals("内网IP", l.getLoginLocation());
        assertEquals("Chrome", l.getBrowser());
        assertEquals("Windows", l.getOs());
        assertEquals("0", l.getStatus());
        assertEquals("登录成功", l.getMsg());

        assertThat(RemoteLogServiceImpl.class.getMethod("saveLog", RemoteOperLogBo.class).getAnnotation(Async.class)).isNotNull();
        assertThat(RemoteLogServiceImpl.class.getMethod("saveLoginInfo", RemoteLoginInfoBo.class).getAnnotation(Async.class)).isNotNull();
    }

    /**
     * 用 public 的 setter 设置字段（用反射设置，测试编译不依赖字段是否已存在）
     */
    private static void set(Object target, String property, Class<?> type, Object value) throws Exception {
        String setter = "set" + Character.toUpperCase(property.charAt(0)) + property.substring(1);
        target.getClass().getMethod(setter, type).invoke(target, value);
    }

    @Test
    @DisplayName("操作日志：操作人 ID、部门 ID、客户端、设备、浏览器、操作系统经跨模块对象写入表中")
    void operLogUserColumns() throws Exception {
        assertEquals(Long.class, RemoteOperLogBo.class.getMethod("getUserId").getReturnType());
        assertEquals(Long.class, RemoteOperLogBo.class.getMethod("getDeptId").getReturnType());
        for (String name : List.of("getClientKey", "getDeviceType", "getBrowser", "getOs")) {
            assertEquals(String.class, RemoteOperLogBo.class.getMethod(name).getReturnType());
        }

        SysOperLogMapper mapper = SystemTestSupport.mapper(SysOperLogMapper.class);
        RemoteLogServiceImpl remote = new RemoteLogServiceImpl(new SysOperLogServiceImpl(mapper), mock(ISysLoginInfoService.class));
        RemoteOperLogBo op = new RemoteOperLogBo();
        op.setTitle("用户管理");
        set(op, "userId", Long.class, 7L);
        set(op, "deptId", Long.class, 103L);
        set(op, "clientKey", String.class, "pc");
        set(op, "deviceType", String.class, "pc");
        set(op, "browser", String.class, "Chrome");
        set(op, "os", String.class, "Windows 11");
        remote.saveLog(op);

        ArgumentCaptor<SysOperLog> saved = ArgumentCaptor.forClass(SysOperLog.class);
        verify(mapper).insert(saved.capture());
        SysOperLog row = saved.getValue();
        assertEquals("用户管理", row.getTitle());
        assertEquals(7L, row.getUserId());
        assertEquals(103L, row.getDeptId());
        assertEquals("pc", row.getClientKey());
        assertEquals("pc", row.getDeviceType());
        assertEquals("Chrome", row.getBrowser());
        assertEquals("Windows 11", row.getOs());
    }

    private static SysSocialVo socialVo() {
        SysSocialVo vo = new SysSocialVo();
        vo.setId(1L);
        vo.setUserId(100L);
        vo.setAuthId("gitee123");
        vo.setSource("gitee");
        vo.setAccessToken("at");
        vo.setExpireIn(7200);
        vo.setRefreshToken("rt");
        vo.setOpenId("oid");
        vo.setUserName("u");
        vo.setNickName("n");
        vo.setEmail("e@x.com");
        vo.setAvatar("a.png");
        vo.setAccessCode("ac");
        vo.setUnionId("uid");
        vo.setScope("s");
        vo.setTokenType("bearer");
        vo.setIdToken("it");
        vo.setMacAlgorithm("ma");
        vo.setMacKey("mk");
        vo.setCode("c");
        vo.setOauthToken("ot");
        vo.setOauthTokenSecret("ots");
        return vo;
    }

    @Test
    @DisplayName("第三方账号：查询结果连同令牌转为跨模块对象（供认证服务）；绑定、更新、解绑转交服务")
    void social() {
        ISysSocialService socialService = mock(ISysSocialService.class);
        RemoteSocialServiceImpl remote = new RemoteSocialServiceImpl(socialService);
        when(socialService.selectByAuthId("gitee123")).thenReturn(List.of(socialVo()));
        RemoteSocialVo vo = remote.selectByAuthId("gitee123").get(0);
        assertEquals(1L, vo.getId());
        assertEquals(100L, vo.getUserId());
        assertEquals("gitee123", vo.getAuthId());
        assertEquals("gitee", vo.getSource());
        assertEquals("at", vo.getAccessToken());
        assertEquals(7200, vo.getExpireIn());
        assertEquals("rt", vo.getRefreshToken());
        assertEquals("oid", vo.getOpenId());
        assertEquals("ac", vo.getAccessCode());
        assertEquals("it", vo.getIdToken());
        assertEquals("mk", vo.getMacKey());
        assertEquals("ots", vo.getOauthTokenSecret());

        when(socialService.queryList(any())).thenReturn(List.of(socialVo()));
        RemoteSocialBo query = new RemoteSocialBo();
        query.setUserId(100L);
        query.setSource("gitee");
        query.setAuthId("gitee123");
        assertThat(remote.queryList(query)).hasSize(1);
        ArgumentCaptor<SysSocialBo> queried = ArgumentCaptor.forClass(SysSocialBo.class);
        verify(socialService).queryList(queried.capture());
        assertEquals(100L, queried.getValue().getUserId());
        assertEquals("gitee", queried.getValue().getSource());
        assertEquals("gitee123", queried.getValue().getAuthId());

        RemoteSocialBo bind = new RemoteSocialBo();
        bind.setUserId(100L);
        bind.setAuthId("gitee123");
        bind.setSource("gitee");
        bind.setAccessToken("at");
        bind.setExpireIn(60);
        bind.setOauthTokenSecret("ots");
        remote.insertByBo(bind);
        ArgumentCaptor<SysSocialBo> inserted = ArgumentCaptor.forClass(SysSocialBo.class);
        verify(socialService).insertByBo(inserted.capture());
        assertEquals("at", inserted.getValue().getAccessToken());
        assertEquals(60, inserted.getValue().getExpireIn());
        assertEquals("ots", inserted.getValue().getOauthTokenSecret());

        bind.setId(1L);
        remote.updateByBo(bind);
        ArgumentCaptor<SysSocialBo> updated = ArgumentCaptor.forClass(SysSocialBo.class);
        verify(socialService).updateByBo(updated.capture());
        assertEquals(1L, updated.getValue().getId());

        remote.deleteWithValidById(1L);
        verify(socialService).deleteWithValidById(1L);
    }
}
