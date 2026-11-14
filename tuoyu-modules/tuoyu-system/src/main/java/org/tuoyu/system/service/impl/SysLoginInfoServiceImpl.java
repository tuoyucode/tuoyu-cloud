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
import org.tuoyu.system.domain.SysLoginInfo;
import org.tuoyu.system.domain.bo.SysLoginInfoBo;
import org.tuoyu.system.domain.vo.SysLoginInfoVo;
import org.tuoyu.system.mapper.SysLoginInfoMapper;
import org.tuoyu.system.service.ISysLoginInfoService;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * 登录日志服务：日志按当前租户写入与查询，有日志查询权限的人看本租户全部日志
 *
 * @author tuoyu
 */
@RequiredArgsConstructor
@Service
public class SysLoginInfoServiceImpl implements ISysLoginInfoService {

    private final SysLoginInfoMapper loginInfoMapper;

    @Override
    public PageResult<SysLoginInfoVo> selectPageLoginInfoList(SysLoginInfoBo loginInfo, PageParam pageParam) {
        // 没有传排序时按最新在前；传了排序时不加默认排序，否则会排在用户的排序前面
        return PageResults.of(loginInfoMapper.selectPage(pageParam.toPage(SysLoginInfo.class),
            buildQueryWrapper(loginInfo).orderByDesc(!pageParam.hasSort(), SysLoginInfo::getInfoId).build()), SysLoginInfoVo.class);
    }

    @Override
    public void insertLoginInfo(SysLoginInfoBo loginInfo) {
        SysLoginInfo add = BeanMapper.map(loginInfo, SysLoginInfo.class);
        // 保留事件中的登录时间（日志异步写入，晚于登录发生）；没有时取当前时间
        if (add.getLoginTime() == null) {
            add.setLoginTime(LocalDateTime.now());
        }
        loginInfoMapper.insert(add);
    }

    @Override
    public List<SysLoginInfoVo> selectLoginInfoList(SysLoginInfoBo loginInfo) {
        return BeanMapper.mapList(loginInfoMapper.selectList(buildQueryWrapper(loginInfo)
            .orderByDesc(SysLoginInfo::getInfoId).build()), SysLoginInfoVo.class);
    }

    @Override
    public long countLoginInfoList(SysLoginInfoBo loginInfo) {
        return loginInfoMapper.selectPage(PageParam.countOnly(), buildQueryWrapper(loginInfo).build()).getTotal();
    }

    @Override
    public void deleteLoginInfoByIds(Long[] infoIds) {
        if (loginInfoMapper.deleteByIds(Arrays.asList(infoIds)) == 0) {
            throw new ServiceException("删除登录日志失败，记录不存在");
        }
    }

    @Override
    public void cleanLoginInfo() {
        // 空条件删除，租户插件给它加当前租户的条件（关闭多租户时删全部）
        loginInfoMapper.delete(QueryBuilder.lambda(SysLoginInfo.class).build());
    }

    /**
     * 列表与统计共用的查询条件
     */
    private LambdaQueryBuilder<SysLoginInfo> buildQueryWrapper(SysLoginInfoBo bo) {
        return QueryBuilder.lambda(SysLoginInfo.class)
            .likeIfText(SysLoginInfo::getIpaddr, bo.getIpaddr())
            .eqIfText(SysLoginInfo::getStatus, bo.getStatus())
            .likeIfText(SysLoginInfo::getUserName, bo.getUserName())
            .betweenParams(SysLoginInfo::getLoginTime, bo.getParams(), "beginTime", "endTime");
    }

}
