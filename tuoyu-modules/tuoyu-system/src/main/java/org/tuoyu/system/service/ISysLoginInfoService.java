package org.tuoyu.system.service;

import org.tuoyu.common.core.domain.PageResult;
import org.tuoyu.common.mybatis.core.page.PageParam;
import org.tuoyu.system.domain.bo.SysLoginInfoBo;
import org.tuoyu.system.domain.vo.SysLoginInfoVo;

import java.util.List;

/**
 * 登录日志服务接口
 *
 * @author tuoyu
 */
public interface ISysLoginInfoService {

    /**
     * 分页查询登录日志
     *
     * @param loginInfo 查询条件
     * @param pageParam 分页参数
     * @return 登录日志分页
     */
    PageResult<SysLoginInfoVo> selectPageLoginInfoList(SysLoginInfoBo loginInfo, PageParam pageParam);

    /**
     * 写入登录日志。登录时间为空时取当前时间；不为空时保留（日志异步写入，事件中的时间是登录发生的时间）
     *
     * @param loginInfo 登录日志
     */
    void insertLoginInfo(SysLoginInfoBo loginInfo);

    /**
     * 查询登录日志列表（导出用，按日志主键倒序）
     *
     * @param loginInfo 查询条件
     * @return 登录日志列表
     */
    List<SysLoginInfoVo> selectLoginInfoList(SysLoginInfoBo loginInfo);

    /**
     * 统计符合条件的登录日志行数（导出前检查行数用）
     *
     * @param loginInfo 查询条件
     * @return 行数
     */
    long countLoginInfoList(SysLoginInfoBo loginInfo);

    /**
     * 批量删除登录日志
     *
     * @param infoIds 日志主键数组
     * @throws org.tuoyu.common.core.exception.ServiceException 没有删除任何记录时
     */
    void deleteLoginInfoByIds(Long[] infoIds);

    /**
     * 清空登录日志（只清当前租户的记录，关闭多租户时清全部）
     */
    void cleanLoginInfo();

}
