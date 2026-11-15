package org.tuoyu.workflow.service;

import org.tuoyu.common.core.domain.PageResult;
import org.tuoyu.common.mybatis.core.page.PageParam;
import org.tuoyu.system.api.domain.bo.RemoteTaskAssigneeBo;
import org.tuoyu.system.api.domain.vo.RemoteTaskAssigneeVo;
import org.tuoyu.workflow.domain.bo.FlowSpelBo;
import org.tuoyu.workflow.domain.vo.FlowSpelVo;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 流程表达式 服务层
 *
 * @author tuoyu
 */
public interface IFlwSpelService {

    /**
     * 查询流程表达式详情
     *
     * @param id 主键 ID
     * @return 表达式视图，不存在时为 null
     */
    FlowSpelVo queryById(Long id);

    /**
     * 分页查询流程表达式
     *
     * @param bo        查询条件
     * @param pageParam 分页
     * @return 分页结果
     */
    PageResult<FlowSpelVo> queryPageList(FlowSpelBo bo, PageParam pageParam);

    /**
     * 新增流程表达式：表达式内容唯一
     *
     * @param bo 表达式信息
     */
    void insertByBo(FlowSpelBo bo);

    /**
     * 修改流程表达式：表达式内容唯一
     *
     * @param bo 表达式信息
     */
    void updateByBo(FlowSpelBo bo);

    /**
     * 批量删除流程表达式
     *
     * @param ids     主键 ID
     * @param isValid 保留参数，不影响行为
     */
    void deleteWithValidByIds(Collection<Long> ids, Boolean isValid);

    /**
     * 流程设计器选择表达式作为办理人
     *
     * @param taskQuery 查询条件
     * @return 分页的办理人列表（存储标识为表达式本身）
     */
    RemoteTaskAssigneeVo selectSpelByTaskAssigneeList(RemoteTaskAssigneeBo taskQuery);

    /**
     * 按表达式查询备注（办理人回显）
     *
     * @param viewSpels 表达式列表
     * @return 表达式到备注的映射，入参为空时为空 Map
     */
    Map<String, String> selectRemarksBySpels(List<String> viewSpels);

}
