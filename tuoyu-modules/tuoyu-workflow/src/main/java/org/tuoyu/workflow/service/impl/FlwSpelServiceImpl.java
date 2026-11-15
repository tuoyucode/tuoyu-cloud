package org.tuoyu.workflow.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.tuoyu.common.core.domain.PageResult;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.core.utils.BeanMapper;
import org.tuoyu.common.core.utils.StringUtils;
import org.tuoyu.common.mybatis.core.page.PageParam;
import org.tuoyu.common.mybatis.core.page.PageResults;
import org.tuoyu.common.mybatis.core.query.LambdaQueryBuilder;
import org.tuoyu.common.mybatis.core.query.QueryBuilder;
import org.tuoyu.system.api.domain.bo.RemoteTaskAssigneeBo;
import org.tuoyu.system.api.domain.vo.RemoteTaskAssigneeVo;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.domain.FlowSpel;
import org.tuoyu.workflow.domain.bo.FlowSpelBo;
import org.tuoyu.workflow.domain.vo.FlowSpelVo;
import org.tuoyu.workflow.mapper.FlwSpelMapper;
import org.tuoyu.workflow.service.IFlwSpelService;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 流程表达式 服务层实现。表达式目录是设计器的可选项，保存时不做求值；
 * 运行时的求值范围由流程表达式求值器限制
 *
 * @author tuoyu
 */
@ConditionalOnEnable
@RequiredArgsConstructor
@Service
public class FlwSpelServiceImpl implements IFlwSpelService {

    private final FlwSpelMapper baseMapper;

    @Override
    public FlowSpelVo queryById(Long id) {
        FlowSpel spel = baseMapper.selectById(id);
        return spel == null ? null : BeanMapper.map(spel, FlowSpelVo.class);
    }

    @Override
    public PageResult<FlowSpelVo> queryPageList(FlowSpelBo bo, PageParam pageParam) {
        return PageResults.of(baseMapper.selectPage(pageParam.toPage(FlowSpel.class), listQuery(bo).build()),
            FlowSpelVo.class);
    }

    @Override
    public void insertByBo(FlowSpelBo bo) {
        checkExpressionUnique(bo);
        FlowSpel entity = BeanMapper.map(bo, FlowSpel.class);
        baseMapper.insert(entity);
        bo.setId(entity.getId());
    }

    @Override
    public void updateByBo(FlowSpelBo bo) {
        checkExpressionUnique(bo);
        if (baseMapper.updateById(BeanMapper.map(bo, FlowSpel.class)) == 0) {
            throw new ServiceException("流程spel表达式定义不存在，无法修改");
        }
    }

    @Override
    public void deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (baseMapper.deleteByIds(ids) == 0) {
            throw new ServiceException("删除流程表达式失败，表达式不存在");
        }
    }

    @Override
    public RemoteTaskAssigneeVo selectSpelByTaskAssigneeList(RemoteTaskAssigneeBo taskQuery) {
        FlowSpelBo bo = new FlowSpelBo();
        bo.setViewSpel(taskQuery.getHandlerCode());
        bo.setRemark(taskQuery.getHandlerName());
        bo.setStatus("0");
        Map<String, Object> params = new HashMap<>();
        params.put("beginTime", taskQuery.getBeginTime());
        params.put("endTime", taskQuery.getEndTime());
        bo.setParams(params);
        PageResult<FlowSpelVo> page = queryPageList(bo, new PageParam(taskQuery.getPage(), taskQuery.getPageSize()));
        return new RemoteTaskAssigneeVo(page.getTotal(), RemoteTaskAssigneeVo.convertToHandlerList(page.getItems(),
            FlowSpelVo::getViewSpel, row -> "", FlowSpelVo::getRemark, row -> "", FlowSpelVo::getCreateTime));
    }

    @Override
    public Map<String, String> selectRemarksBySpels(List<String> viewSpels) {
        if (viewSpels == null || viewSpels.isEmpty()) {
            return Map.of();
        }
        return baseMapper.selectList(QueryBuilder.lambda(FlowSpel.class)
                .select(FlowSpel::getViewSpel, FlowSpel::getRemark)
                .in(FlowSpel::getViewSpel, viewSpels)
                .build())
            .stream().collect(Collectors.toMap(FlowSpel::getViewSpel, FlowSpel::getRemark, (first, second) -> first));
    }

    /**
     * 表达式列表与分页共用的查询条件
     */
    private LambdaQueryBuilder<FlowSpel> listQuery(FlowSpelBo bo) {
        return QueryBuilder.lambda(FlowSpel.class)
            .likeIfText(FlowSpel::getComponentName, bo.getComponentName())
            .likeIfText(FlowSpel::getMethodName, bo.getMethodName())
            .eqIfText(FlowSpel::getMethodParams, bo.getMethodParams())
            .eqIfText(FlowSpel::getViewSpel, bo.getViewSpel())
            .eqIfText(FlowSpel::getStatus, bo.getStatus())
            .likeIfText(FlowSpel::getRemark, bo.getRemark())
            .betweenParams(FlowSpel::getCreateTime, bo.getParams(), "beginTime", "endTime")
            .orderByAsc(FlowSpel::getId);
    }

    /**
     * 表达式内容唯一
     */
    private void checkExpressionUnique(FlowSpelBo bo) {
        if (StringUtils.isNotBlank(bo.getViewSpel()) && baseMapper.exists(QueryBuilder.lambda(FlowSpel.class)
            .eq(FlowSpel::getViewSpel, bo.getViewSpel())
            .ne(bo.getId() != null, FlowSpel::getId, bo.getId())
            .build())) {
            throw new ServiceException("SpEL表达式已存在，请勿重复添加");
        }
    }

}
