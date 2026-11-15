package org.tuoyu.workflow.domain.vo;

import lombok.Data;
import org.tuoyu.common.translation.annotation.Translation;
import org.tuoyu.common.translation.constant.TransConstant;
import org.tuoyu.workflow.common.constant.FlowConstant;

import java.time.LocalDateTime;

/**
 * 流程实例视图对象。不实现序列化：实例的流程变量内容很大，不需要进入缓存或会话
 *
 * @author tuoyu
 */
@Data
public class FlowInstanceVo {

    /**
     * 流程实例 ID
     */
    private Long id;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 删除标志
     */
    private String delFlag;

    /**
     * 对应 flow_definition 的 id
     */
    private Long definitionId;

    /**
     * 流程名称
     */
    private String flowName;

    /**
     * 流程编码
     */
    private String flowCode;

    /**
     * 业务 ID
     */
    private String businessId;

    /**
     * 节点类型
     */
    private Integer nodeType;

    /**
     * 开始节点编码
     */
    private String nodeCode;

    /**
     * 开始节点名称
     */
    private String nodeName;

    /**
     * 流程变量（JSON 字符串）
     */
    private String variable;

    /**
     * 流程状态
     */
    private String flowStatus;

    /**
     * 流程状态名称
     */
    private String flowStatusName;

    /**
     * 流程激活状态（0挂起 1激活）
     */
    private Integer activityStatus;

    /**
     * 审批表单是否自定义（Y是 N否）
     */
    private String formCustom;

    /**
     * 审批表单路径
     */
    private String formPath;

    /**
     * 扩展属性
     */
    private String ext;

    /**
     * 流程版本
     */
    private String version;

    /**
     * 发起人用户 ID
     */
    private String createBy;

    /**
     * 发起人昵称
     */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "createBy")
    private String createByName;

    /**
     * 流程类别 ID（字符串）
     */
    private String category;

    /**
     * 流程类别名称
     */
    @Translation(type = FlowConstant.CATEGORY_ID_TO_NAME, mapper = "category")
    private String categoryName;

    /**
     * 业务编码
     */
    private String businessCode;

    /**
     * 业务标题
     */
    private String businessTitle;

}
