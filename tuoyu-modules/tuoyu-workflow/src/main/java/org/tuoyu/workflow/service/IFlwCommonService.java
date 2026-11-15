package org.tuoyu.workflow.service;

import org.tuoyu.common.core.enums.BusinessStatusEnum;
import org.tuoyu.system.api.domain.vo.RemoteUserVo;

import java.util.List;

/**
 * 流程消息与流程公共查询 服务层
 *
 * @author tuoyu
 */
public interface IFlwCommonService {

    /**
     * 通知流程实例的当前办理人（有新任务待处理）
     *
     * @param flowName    流程名称
     * @param instId      流程实例 ID
     * @param messageType 消息类型
     * @param message     通知内容，为空白时使用默认内容
     */
    void sendMessage(String flowName, Long instId, List<String> messageType, String message);

    /**
     * 按消息类型发送通知；当前线程有活动事务时在提交之后发送，回滚时不发送。
     * 消息只是通知，远程服务失败时降级记录，不影响调用方
     *
     * @param messageType 消息类型（站内信、邮箱、短信）
     * @param message     通知内容
     * @param subject     通知标题
     * @param userList    接收人
     * @param path        跳转页面路径，可以为 null
     */
    void sendMessage(List<String> messageType, String message, String subject, List<RemoteUserVo> userList, String path);

    /**
     * 通知流程发起人办理结果
     *
     * @param flowName    流程名称
     * @param status      办理结果状态
     * @param messageType 消息类型
     * @param userList    发起人
     */
    void sendResultMessage(String flowName, BusinessStatusEnum status, List<String> messageType, List<RemoteUserVo> userList);

    /**
     * 查询流程定义的申请人节点编码
     *
     * @param definitionId 流程定义 ID
     * @return 申请人节点编码
     * @throws org.tuoyu.common.core.exception.ServiceException 流程定义缺少申请人节点时
     */
    String applyNodeCode(Long definitionId);

}
