package org.tuoyu.system.dubbo;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.tuoyu.system.api.RemoteLogService;
import org.tuoyu.system.api.domain.bo.RemoteLoginInfoBo;
import org.tuoyu.system.api.domain.bo.RemoteOperLogBo;
import org.tuoyu.system.domain.bo.SysLoginInfoBo;
import org.tuoyu.system.domain.bo.SysOperLogBo;
import org.tuoyu.system.service.ISysLoginInfoService;
import org.tuoyu.system.service.ISysOperLogService;

/**
 * 日志服务的跨模块实现。写入异步执行，调用方不等待；租户等上下文由任务装饰器透传
 *
 * @author tuoyu
 */
@RequiredArgsConstructor
@Service
public class RemoteLogServiceImpl implements RemoteLogService {

    private final ISysOperLogService operLogService;

    private final ISysLoginInfoService loginInfoService;

    @Async
    @Override
    public void saveLog(RemoteOperLogBo sysOperLog) {
        SysOperLogBo bo = new SysOperLogBo();
        bo.setOperId(sysOperLog.getOperId());
        bo.setTitle(sysOperLog.getTitle());
        bo.setBusinessType(sysOperLog.getBusinessType());
        bo.setMethod(sysOperLog.getMethod());
        bo.setRequestMethod(sysOperLog.getRequestMethod());
        bo.setOperatorType(sysOperLog.getOperatorType());
        bo.setOperName(sysOperLog.getOperName());
        bo.setUserId(sysOperLog.getUserId());
        bo.setDeptId(sysOperLog.getDeptId());
        bo.setDeptName(sysOperLog.getDeptName());
        bo.setClientKey(sysOperLog.getClientKey());
        bo.setDeviceType(sysOperLog.getDeviceType());
        bo.setBrowser(sysOperLog.getBrowser());
        bo.setOs(sysOperLog.getOs());
        bo.setOperUrl(sysOperLog.getOperUrl());
        bo.setOperIp(sysOperLog.getOperIp());
        bo.setOperLocation(sysOperLog.getOperLocation());
        bo.setOperParam(sysOperLog.getOperParam());
        bo.setJsonResult(sysOperLog.getJsonResult());
        bo.setStatus(sysOperLog.getStatus());
        bo.setErrorMsg(sysOperLog.getErrorMsg());
        bo.setOperTime(sysOperLog.getOperTime());
        bo.setCostTime(sysOperLog.getCostTime());
        bo.setParams(sysOperLog.getParams());
        operLogService.insertOperlog(bo);
    }

    @Async
    @Override
    public void saveLoginInfo(RemoteLoginInfoBo sysLoginInfo) {
        SysLoginInfoBo bo = new SysLoginInfoBo();
        bo.setInfoId(sysLoginInfo.getInfoId());
        bo.setUserName(sysLoginInfo.getUserName());
        bo.setClientKey(sysLoginInfo.getClientKey());
        bo.setDeviceType(sysLoginInfo.getDeviceType());
        bo.setIpaddr(sysLoginInfo.getIpaddr());
        bo.setLoginLocation(sysLoginInfo.getLoginLocation());
        bo.setBrowser(sysLoginInfo.getBrowser());
        bo.setOs(sysLoginInfo.getOs());
        bo.setStatus(sysLoginInfo.getStatus());
        bo.setMsg(sysLoginInfo.getMsg());
        bo.setLoginTime(sysLoginInfo.getLoginTime());
        bo.setParams(sysLoginInfo.getParams());
        loginInfoService.insertLoginInfo(bo);
    }

}
