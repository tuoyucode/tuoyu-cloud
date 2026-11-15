package org.tuoyu.workflow.domain.vo;

import lombok.Data;
import org.dromara.warm.flow.core.entity.User;
import org.tuoyu.common.translation.annotation.Translation;
import org.tuoyu.common.translation.constant.TransConstant;
import org.tuoyu.workflow.common.constant.FlowConstant;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 待办任务视图对象
 *
 * @author tuoyu
 */
@Data
public class FlowTaskVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 任务 ID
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
     * 对应 flow_instance 的 id
     */
    private Long instanceId;

    /**
     * 流程名称
     */
    private String flowName;

    /**
     * 业务 ID
     */
    private String businessId;

    /**
     * 节点编码
     */
    private String nodeCode;

    /**
     * 节点名称
     */
    private String nodeName;

    /**
     * 节点类型
     */
    private Integer nodeType;

    /**
     * 办理人存储标识
     */
    private List<String> permissionList;

    /**
     * 任务关联的办理人
     */
    private List<User> userList;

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
     * 流程状态
     */
    private String flowStatus;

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
     * 流程状态名称
     */
    @Translation(type = TransConstant.DICT_TYPE_TO_LABEL, mapper = "flowStatus", other = "wf_business_status")
    private String flowStatusName;

    /**
     * 办理人类型（flow_user.type）
     */
    private String type;

    /**
     * 办理人用户 ID，逗号分隔
     */
    private String assigneeIds;

    /**
     * 办理人昵称
     */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "assigneeIds")
    private String assigneeNames;

    /**
     * 当前任务的处理人
     */
    private String processedBy;

    /**
     * 当前任务处理人的昵称
     */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "processedBy")
    private String processedByName;

    /**
     * 会签、票签的通过比例
     */
    private String nodeRatio;

    /**
     * 创建者用户 ID
     */
    private String createBy;

    /**
     * 创建者昵称
     */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "createBy")
    private String createByName;

    /**
     * 是否为申请人节点
     */
    private Boolean applyNode;

    /**
     * 节点按钮权限
     */
    private List<ButtonPermissionVo> buttonList;

    /**
     * 抄送人列表
     */
    private List<FlowCopyVo> copyList;

    /**
     * 节点自定义参数
     */
    private Map<String, String> varList;

    /**
     * 业务编码
     */
    private String businessCode;

    /**
     * 业务标题
     */
    private String businessTitle;

}
