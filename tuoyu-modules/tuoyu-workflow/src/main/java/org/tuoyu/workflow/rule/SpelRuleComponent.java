package org.tuoyu.workflow.rule;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.system.api.RemoteDeptService;
import org.tuoyu.workflow.common.ConditionalOnEnable;

/**
 * 流程表达式中的白名单 Bean：节点办理人等表达式经
 * {@code #{@spelRuleComponent.selectDeptLeaderById(#initiatorDeptId)}} 引用，
 * Bean 名称与方法签名保存在流程定义与种子数据中，不能变更
 *
 * @author tuoyu
 */
@ConditionalOnEnable
@RequiredArgsConstructor
@Component("spelRuleComponent")
public class SpelRuleComponent {

    private final RemoteDeptService deptService;

    /**
     * 取部门的负责人作为办理人
     *
     * @param initiatorDeptId 部门 ID（发起人部门）
     * @return 负责人用户 ID
     * @throws ServiceException 部门未设置负责人时
     */
    public Long selectDeptLeaderById(Long initiatorDeptId) {
        Long leaderId = deptService.selectDeptLeaderById(initiatorDeptId);
        if (leaderId == null) {
            throw new ServiceException("当前部门未设置负责人，请联系管理员操作。");
        }
        return leaderId;
    }

}
