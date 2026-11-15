package org.tuoyu.workflow.domain.vo;

import lombok.Data;
import org.dromara.warm.flow.core.enums.CooperateType;
import org.tuoyu.common.core.utils.DateUtils;
import org.tuoyu.common.translation.annotation.Translation;
import org.tuoyu.common.translation.constant.TransConstant;
import org.tuoyu.workflow.common.constant.FlowConstant;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 历史任务（已办）视图对象
 *
 * @author tuoyu
 */
@Data
public class FlowHisTaskVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 历史任务 ID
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
     * 对应 flow_instance 的 id
     */
    private Long instanceId;

    /**
     * 任务 ID（协办产生的历史记录沿用原任务 ID）
     */
    private Long taskId;

    /**
     * 协作方式（1无 2转办 3委派 4会签 5票签 6加签 7减签）
     */
    private Integer cooperateType;

    /**
     * 协作方式名称
     */
    private String cooperateTypeName;

    /**
     * 业务 ID
     */
    private String businessId;

    /**
     * 开始节点编码
     */
    private String nodeCode;

    /**
     * 开始节点名称
     */
    private String nodeName;

    /**
     * 节点类型
     */
    private Integer nodeType;

    /**
     * 目标节点编码
     */
    private String targetNodeCode;

    /**
     * 目标节点名称
     */
    private String targetNodeName;

    /**
     * 办理人用户 ID
     */
    private String approver;

    /**
     * 办理人昵称
     */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "approver")
    private String approverName;

    /**
     * 协办人用户 ID
     */
    private String collaborator;

    /**
     * 办理人存储标识
     */
    private List<String> permissionList;

    /**
     * 跳转类型（PASS审批通过 REJECT退回）
     */
    private String skipType;

    /**
     * 流程状态
     */
    private String flowStatus;

    /**
     * 任务状态
     */
    private String flowTaskStatus;

    /**
     * 任务状态名称
     */
    private String flowStatusName;

    /**
     * 审批意见
     */
    private String message;

    /**
     * 扩展属性
     */
    private String ext;

    /**
     * 创建者（办理人）用户 ID
     */
    private String createBy;

    /**
     * 创建者昵称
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
     * 审批表单是否自定义（Y是 N否）
     */
    private String formCustom;

    /**
     * 审批表单路径
     */
    private String formPath;

    /**
     * 流程编码
     */
    private String flowCode;

    /**
     * 流程版本
     */
    private String version;

    /**
     * 运行时长（办理耗时）
     */
    private String runDuration;

    /**
     * 业务编码
     */
    private String businessCode;

    /**
     * 业务标题
     */
    private String businessTitle;

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
        refreshRunDuration();
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
        refreshRunDuration();
    }

    public void setCooperateType(Integer cooperateType) {
        this.cooperateType = cooperateType;
        this.cooperateTypeName = CooperateType.getValueByKey(cooperateType);
    }

    /**
     * 创建、更新时间都有时计算运行时长
     */
    private void refreshRunDuration() {
        if (createTime != null && updateTime != null) {
            runDuration = DateUtils.formatBetweenBySecond(updateTime, createTime);
        }
    }

}
