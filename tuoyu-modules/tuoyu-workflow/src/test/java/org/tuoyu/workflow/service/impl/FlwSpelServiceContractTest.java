package org.tuoyu.workflow.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.tuoyu.common.core.domain.PageResult;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.mybatis.core.page.PageParam;
import org.tuoyu.system.api.domain.bo.RemoteTaskAssigneeBo;
import org.tuoyu.system.api.domain.vo.RemoteTaskAssigneeVo;
import org.tuoyu.workflow.domain.FlowSpel;
import org.tuoyu.workflow.domain.bo.FlowSpelBo;
import org.tuoyu.workflow.domain.vo.FlowSpelVo;
import org.tuoyu.workflow.mapper.FlwSpelMapper;
import org.tuoyu.workflow.support.ServiceFactory;
import org.tuoyu.workflow.support.Tables;
import org.tuoyu.workflow.support.WorkflowTestContext;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("流程表达式服务")
class FlwSpelServiceContractTest {

    private WorkflowTestContext ctx;
    private FlwSpelMapper mapper;
    private FlwSpelServiceImpl service;

    @BeforeAll
    static void tables() {
        Tables.register();
    }

    @BeforeEach
    void setUp() {
        ctx = WorkflowTestContext.open().loginAs(7L);
        mapper = mock(FlwSpelMapper.class);
        service = ServiceFactory.create(FlwSpelServiceImpl.class, mapper);
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    private static FlowSpel spel(Long id, String viewSpel, String remark) {
        FlowSpel spel = new FlowSpel();
        spel.setId(id);
        spel.setViewSpel(viewSpel);
        spel.setRemark(remark);
        spel.setStatus("0");
        spel.setCreateTime(LocalDateTime.of(2026, 1, 1, 8, 0));
        return spel;
    }

    @Test
    @DisplayName("删除：删掉至少一条时成功；一条都没删掉时说明原因")
    void delete() {
        when(mapper.deleteByIds(List.of(1L))).thenReturn(1);
        assertThatCode(() -> service.deleteWithValidByIds(List.of(1L), true)).doesNotThrowAnyException();
        verify(mapper).deleteByIds(List.of(1L));

        when(mapper.deleteByIds(List.of(2L))).thenReturn(0);
        assertThatThrownBy(() -> service.deleteWithValidByIds(List.of(2L), false))
            .isInstanceOf(ServiceException.class).hasMessage("删除流程表达式失败，表达式不存在");
    }

    @Test
    @DisplayName("新增：表达式重复时拒绝；成功后回填主键")
    void insert() {
        FlowSpelBo bo = new FlowSpelBo();
        bo.setViewSpel("${initiator}");
        bo.setStatus("0");
        when(mapper.exists(any())).thenReturn(true);
        assertThatThrownBy(() -> service.insertByBo(bo))
            .isInstanceOf(ServiceException.class).hasMessage("SpEL表达式已存在，请勿重复添加");
        verify(mapper, never()).insert(any(FlowSpel.class));

        when(mapper.exists(any())).thenReturn(false);
        when(mapper.insert(any(FlowSpel.class))).thenAnswer(inv -> {
            inv.<FlowSpel>getArgument(0).setId(99L);
            return 1;
        });
        service.insertByBo(bo);
        assertThat(bo.getId()).isEqualTo(99L);
    }

    @Test
    @DisplayName("修改：表达式与其他记录重复、记录不存在时拒绝")
    void update() {
        FlowSpelBo bo = new FlowSpelBo();
        bo.setId(5L);
        bo.setViewSpel("${initiator}");
        bo.setStatus("0");
        when(mapper.exists(any())).thenReturn(true);
        assertThatThrownBy(() -> service.updateByBo(bo))
            .isInstanceOf(ServiceException.class).hasMessage("SpEL表达式已存在，请勿重复添加");

        when(mapper.exists(any())).thenReturn(false);
        when(mapper.updateById(any(FlowSpel.class))).thenReturn(0);
        assertThatThrownBy(() -> service.updateByBo(bo))
            .isInstanceOf(ServiceException.class).hasMessage("流程spel表达式定义不存在，无法修改");

        when(mapper.updateById(any(FlowSpel.class))).thenReturn(1);
        assertThatCode(() -> service.updateByBo(bo)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("详情与分页")
    void queries() {
        when(mapper.selectById(1L)).thenReturn(spel(1L, "${initiator}", "流程发起人"));
        FlowSpelVo vo = service.queryById(1L);
        assertThat(vo.getViewSpel()).isEqualTo("${initiator}");
        assertThat(service.queryById(2L)).isNull();

        Page<FlowSpel> page = new Page<>(1, 10);
        page.setRecords(List.of(spel(1L, "${initiator}", "流程发起人")));
        page.setTotal(1);
        when(mapper.selectPage(any(), any())).thenReturn(page);
        PageResult<FlowSpelVo> result = service.queryPageList(new FlowSpelBo(), new PageParam(1, 10));
        assertThat(result.getTotal()).isEqualTo(1L);
        assertThat(result.getItems()).extracting(FlowSpelVo::getRemark).containsExactly("流程发起人");
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("设计器选择表达式：存储标识为表达式，名称为备注，没有编码与分组；按传入的页码查询")
    void taskAssignee() {
        Page<FlowSpel> page = new Page<>(2, 5);
        page.setRecords(List.of(spel(1L, "${initiator}", "流程发起人")));
        page.setTotal(6);
        when(mapper.selectPage(any(), any())).thenReturn(page);
        RemoteTaskAssigneeBo query = new RemoteTaskAssigneeBo();
        query.setPage(2);
        query.setPageSize(5);
        query.setHandlerCode("${initiator}");

        RemoteTaskAssigneeVo vo = service.selectSpelByTaskAssigneeList(query);

        assertThat(vo.getTotal()).isEqualTo(6L);
        RemoteTaskAssigneeVo.TaskHandler handler = vo.getList().getFirst();
        assertThat(handler.getStorageId()).isEqualTo("${initiator}");
        assertThat(handler.getHandlerCode()).isEmpty();
        assertThat(handler.getHandlerName()).isEqualTo("流程发起人");
        assertThat(handler.getGroupName()).isEmpty();
        assertThat(handler.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 1, 1, 8, 0));
        ArgumentCaptor<Page<FlowSpel>> pageArg = ArgumentCaptor.forClass(Page.class);
        verify(mapper).selectPage(pageArg.capture(), any());
        assertThat(pageArg.getValue().getCurrent()).isEqualTo(2L);
        assertThat(pageArg.getValue().getSize()).isEqualTo(5L);
    }

    @Test
    @DisplayName("按表达式查备注：参数为空时不查库")
    void remarks() {
        assertThat(service.selectRemarksBySpels(List.of())).isEmpty();
        assertThat(service.selectRemarksBySpels(null)).isEmpty();
        verify(mapper, never()).selectList(any());
        when(mapper.selectList(any())).thenReturn(List.of(spel(1L, "${initiator}", "流程发起人")));
        assertThat(service.selectRemarksBySpels(List.of("${initiator}"))).isEqualTo(Map.of("${initiator}", "流程发起人"));
    }

}
