package org.tuoyu.system.service;

import org.tuoyu.common.core.domain.PageResult;
import org.tuoyu.common.mybatis.core.page.PageParam;
import org.tuoyu.system.domain.bo.SysOperLogBo;
import org.tuoyu.system.domain.vo.SysOperLogVo;

import java.util.List;

/**
 * 操作日志服务接口
 *
 * @author tuoyu
 */
public interface ISysOperLogService {

    /**
     * 分页查询操作日志
     *
     * @param operLog   查询条件
     * @param pageParam 分页参数
     * @return 操作日志分页
     */
    PageResult<SysOperLogVo> selectPageOperLogList(SysOperLogBo operLog, PageParam pageParam);

    /**
     * 写入操作日志。操作时间为空时取当前时间；不为空时保留（日志异步写入，事件中的时间是操作发生的时间）
     *
     * @param operLog 操作日志
     */
    void insertOperlog(SysOperLogBo operLog);

    /**
     * 查询操作日志列表（导出用，按日志主键倒序）
     *
     * @param operLog 查询条件
     * @return 操作日志列表
     */
    List<SysOperLogVo> selectOperLogList(SysOperLogBo operLog);

    /**
     * 统计符合条件的操作日志行数（导出前检查行数用）
     *
     * @param operLog 查询条件
     * @return 行数
     */
    long countOperLogList(SysOperLogBo operLog);

    /**
     * 批量删除操作日志
     *
     * @param operIds 日志主键数组
     * @throws org.tuoyu.common.core.exception.ServiceException 没有删除任何记录时
     */
    void deleteOperLogByIds(Long[] operIds);

    /**
     * 清空操作日志（只清当前租户的记录，关闭多租户时清全部）
     */
    void cleanOperLog();

}
