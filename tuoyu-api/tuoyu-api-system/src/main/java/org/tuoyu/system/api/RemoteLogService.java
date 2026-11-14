package org.tuoyu.system.api;

import org.tuoyu.common.rpc.annotation.RemoteApi;
import org.tuoyu.system.api.domain.bo.RemoteLoginInfoBo;
import org.tuoyu.system.api.domain.bo.RemoteOperLogBo;

/**
 * 日志服务：各服务产生的操作日志与登录日志经这里写入系统模块的库。
 * <p>
 * 写入按当前上下文的租户归属；时间取日志对象中的值（操作发生的时间），没有时由系统模块补当前时间。
 *
 * @author tuoyu
 */
@RemoteApi
public interface RemoteLogService {

    /**
     * 保存操作日志
     *
     * @param sysOperLog 操作日志
     */
    void saveLog(RemoteOperLogBo sysOperLog);

    /**
     * 保存登录日志
     *
     * @param sysLoginInfo 登录日志
     */
    void saveLoginInfo(RemoteLoginInfoBo sysLoginInfo);

}
