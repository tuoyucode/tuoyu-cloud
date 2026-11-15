package org.tuoyu.workflow.common.constant;

/**
 * 工作流常量。
 * <p>
 * 流程变量名保存在运行中的流程实例里，页面路径、缓存名与翻译类型和前端、流程设计器约定，取值都不能变更
 *
 * @author tuoyu
 */
public interface FlowConstant {

    /**
     * 流程变量：发起人用户 ID（字符串）
     */
    String INITIATOR = "initiator";

    /**
     * 流程变量：业务 ID
     */
    String BUSINESS_ID = "businessId";

    /**
     * 流程变量：发起人部门 ID（Long）
     */
    String INITIATOR_DEPT_ID = "initiatorDeptId";

    /**
     * 翻译类型：分类 ID → 名称
     */
    String CATEGORY_ID_TO_NAME = "category_id_to_name";

    /**
     * 分类名称缓存（30 天）
     */
    String FLOW_CATEGORY_NAME = "flow_category_name#30d";

    /**
     * 默认分类（种子数据中的根分类“OA审批”），不能删除
     */
    Long FLOW_CATEGORY_ID = 1762300000000000100L;

    /**
     * 流程变量：本次办理是申请人提交（草稿、退回后重新办理时为 true，条件表达式据此识别提交分支）
     */
    String SUBMIT = "submit";

    /**
     * 流程变量：本次抄送名单
     */
    String FLOW_COPY_LIST = "flowCopyList";

    /**
     * 流程变量：消息类型
     */
    String MESSAGE_TYPE = "messageType";

    /**
     * 流程变量：通知内容
     */
    String MESSAGE_NOTICE = "messageNotice";

    /**
     * 前端页面：我的发起
     */
    String PATH_MY_DOCUMENT = "/task/myDocument";

    /**
     * 前端页面：我的待办
     */
    String PATH_TASK_WAITING = "/task/taskWaiting";

    /**
     * 前端页面：我的抄送
     */
    String PATH_TASK_COPY = "/task/taskCopyList";

    /**
     * 字典类型：任务状态
     */
    String WF_TASK_STATUS = "wf_task_status";

    /**
     * 流程变量 / 流程定义扩展：自动审批
     */
    String AUTO_PASS = "autoPass";

    /**
     * 流程变量：业务编码
     */
    String BUSINESS_CODE = "businessCode";

    /**
     * 流程变量：忽略办理权限校验（只由内部代码设置）
     */
    String VAR_IGNORE = "ignore";

    /**
     * 流程变量：忽略委派处理（只由内部代码设置）
     */
    String VAR_IGNORE_DEPUTE = "ignoreDepute";

    /**
     * 流程变量：忽略会签票签处理（只由内部代码设置）
     */
    String VAR_IGNORE_COOPERATE = "ignoreCooperate";

}
