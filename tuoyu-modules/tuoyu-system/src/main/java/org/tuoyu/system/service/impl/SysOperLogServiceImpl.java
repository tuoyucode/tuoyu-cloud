package org.tuoyu.system.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.tuoyu.common.core.domain.PageResult;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.core.utils.BeanMapper;
import org.tuoyu.common.mybatis.core.page.PageParam;
import org.tuoyu.common.mybatis.core.page.PageResults;
import org.tuoyu.common.mybatis.core.query.LambdaQueryBuilder;
import org.tuoyu.common.mybatis.core.query.QueryBuilder;
import org.tuoyu.system.domain.SysOperLog;
import org.tuoyu.system.domain.bo.SysOperLogBo;
import org.tuoyu.system.domain.vo.SysOperLogVo;
import org.tuoyu.system.mapper.SysOperLogMapper;
import org.tuoyu.system.service.ISysOperLogService;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * 操作日志服务：日志按当前租户写入与查询，有日志查询权限的人看本租户全部日志
 *
 * @author tuoyu
 */
@RequiredArgsConstructor
@Service
public class SysOperLogServiceImpl implements ISysOperLogService {

    private final SysOperLogMapper operLogMapper;

    @Override
    public PageResult<SysOperLogVo> selectPageOperLogList(SysOperLogBo operLog, PageParam pageParam) {
        // 没有传排序时按最新在前；传了排序时不加默认排序，否则会排在用户的排序前面
        return PageResults.of(operLogMapper.selectPage(pageParam.toPage(SysOperLog.class),
            buildQueryWrapper(operLog).orderByDesc(!pageParam.hasSort(), SysOperLog::getOperId).build()), SysOperLogVo.class);
    }

    @Override
    public void insertOperlog(SysOperLogBo operLog) {
        SysOperLog add = BeanMapper.map(operLog, SysOperLog.class);
        // 保留事件中的操作时间（日志异步写入，晚于操作发生）；没有时取当前时间
        if (add.getOperTime() == null) {
            add.setOperTime(LocalDateTime.now());
        }
        operLogMapper.insert(add);
    }

    @Override
    public List<SysOperLogVo> selectOperLogList(SysOperLogBo operLog) {
        return BeanMapper.mapList(operLogMapper.selectList(buildQueryWrapper(operLog)
            .orderByDesc(SysOperLog::getOperId).build()), SysOperLogVo.class);
    }

    @Override
    public long countOperLogList(SysOperLogBo operLog) {
        return operLogMapper.selectPage(PageParam.countOnly(), buildQueryWrapper(operLog).build()).getTotal();
    }

    @Override
    public void deleteOperLogByIds(Long[] operIds) {
        if (operLogMapper.deleteByIds(Arrays.asList(operIds)) == 0) {
            throw new ServiceException("删除操作日志失败，记录不存在");
        }
    }

    @Override
    public void cleanOperLog() {
        // 空条件删除，租户插件给它加当前租户的条件（关闭多租户时删全部）
        operLogMapper.delete(QueryBuilder.lambda(SysOperLog.class).build());
    }

    /**
     * 列表与统计共用的查询条件
     */
    private LambdaQueryBuilder<SysOperLog> buildQueryWrapper(SysOperLogBo bo) {
        return QueryBuilder.lambda(SysOperLog.class)
            .likeIfText(SysOperLog::getOperIp, bo.getOperIp())
            .likeIfText(SysOperLog::getTitle, bo.getTitle())
            // 0 表示“其它”，用单值过滤时排除（只能经 businessTypes 过滤到它）
            .eq(bo.getBusinessType() != null && bo.getBusinessType() > 0, SysOperLog::getBusinessType, bo.getBusinessType())
            .inIfNotEmpty(SysOperLog::getBusinessType,
                bo.getBusinessTypes() == null ? List.of() : Arrays.asList(bo.getBusinessTypes()))
            .eqIfPresent(SysOperLog::getStatus, bo.getStatus())
            .likeIfText(SysOperLog::getOperName, bo.getOperName())
            .eqIfPresent(SysOperLog::getUserId, bo.getUserId())
            .eqIfPresent(SysOperLog::getDeptId, bo.getDeptId())
            .eqIfText(SysOperLog::getClientKey, bo.getClientKey())
            .eqIfText(SysOperLog::getDeviceType, bo.getDeviceType())
            .likeIfText(SysOperLog::getBrowser, bo.getBrowser())
            .likeIfText(SysOperLog::getOs, bo.getOs())
            .betweenParams(SysOperLog::getOperTime, bo.getParams(), "beginTime", "endTime");
    }

}
