package org.tuoyu.workflow.common;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.workflow.common.constant.FlowConstant;
import org.tuoyu.workflow.common.enums.ButtonPermissionEnum;
import org.tuoyu.workflow.common.enums.CopySettingEnum;
import org.tuoyu.workflow.common.enums.MessageTypeEnum;
import org.tuoyu.workflow.common.enums.NodeExtEnum;
import org.tuoyu.workflow.common.enums.TaskAssigneeEnum;
import org.tuoyu.workflow.common.enums.TaskAssigneeType;
import org.tuoyu.workflow.common.enums.TaskOperationEnum;
import org.tuoyu.workflow.common.enums.TaskStatusEnum;
import org.tuoyu.workflow.common.enums.VariablesEnum;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 常量与枚举的取值：流程变量名、页面路径、状态码等保存在流程实例与历史任务中，或与前端、流程设计器约定，取值不能变。
 */
@DisplayName("工作流常量与枚举的取值")
class WorkflowConstantsContractTest {

    @Test
    @DisplayName("流程变量名、缓存名、页面路径等常量")
    void flowConstants() {
        assertThat(FlowConstant.INITIATOR).isEqualTo("initiator");
        assertThat(FlowConstant.BUSINESS_ID).isEqualTo("businessId");
        assertThat(FlowConstant.INITIATOR_DEPT_ID).isEqualTo("initiatorDeptId");
        assertThat(FlowConstant.CATEGORY_ID_TO_NAME).isEqualTo("category_id_to_name");
        assertThat(FlowConstant.FLOW_CATEGORY_NAME).isEqualTo("flow_category_name#30d");
        assertThat(FlowConstant.FLOW_CATEGORY_ID).isEqualTo(1762300000000000100L);
        assertThat(FlowConstant.SUBMIT).isEqualTo("submit");
        assertThat(FlowConstant.FLOW_COPY_LIST).isEqualTo("flowCopyList");
        assertThat(FlowConstant.MESSAGE_TYPE).isEqualTo("messageType");
        assertThat(FlowConstant.MESSAGE_NOTICE).isEqualTo("messageNotice");
        assertThat(FlowConstant.PATH_MY_DOCUMENT).isEqualTo("/task/myDocument");
        assertThat(FlowConstant.PATH_TASK_WAITING).isEqualTo("/task/taskWaiting");
        assertThat(FlowConstant.PATH_TASK_COPY).isEqualTo("/task/taskCopyList");
        assertThat(FlowConstant.WF_TASK_STATUS).isEqualTo("wf_task_status");
        assertThat(FlowConstant.AUTO_PASS).isEqualTo("autoPass");
        assertThat(FlowConstant.BUSINESS_CODE).isEqualTo("businessCode");
        assertThat(FlowConstant.VAR_IGNORE).isEqualTo("ignore");
        assertThat(FlowConstant.VAR_IGNORE_DEPUTE).isEqualTo("ignoreDepute");
        assertThat(FlowConstant.VAR_IGNORE_COOPERATE).isEqualTo("ignoreCooperate");
    }

    @Test
    @DisplayName("工作流开关：warm-flow.enabled=true 时才装配")
    void conditionalOnEnable() {
        ConditionalOnProperty property = ConditionalOnEnable.class.getAnnotation(ConditionalOnProperty.class);
        assertThat(property).isNotNull();
        assertThat(property.value()).containsExactly("warm-flow.enabled");
        assertThat(property.havingValue()).isEqualTo("true");
    }

    @Test
    @DisplayName("任务状态：取值、描述与“通过或退回”的判断")
    void taskStatus() {
        assertThat(Arrays.stream(TaskStatusEnum.values()).map(TaskStatusEnum::getStatus))
            .containsExactly("cancel", "pass", "waiting", "invalid", "back", "termination", "transfer", "depute",
                "copy", "sign", "sign_off", "timeout");
        assertThat(Arrays.stream(TaskStatusEnum.values()).map(TaskStatusEnum::getDesc))
            .containsExactly("撤销", "通过", "待审核", "作废", "退回", "终止", "转办", "委托", "抄送", "加签", "减签", "超时");
        assertThat(TaskStatusEnum.isPassOrBack("pass")).isTrue();
        assertThat(TaskStatusEnum.isPassOrBack("back")).isTrue();
        assertThat(TaskStatusEnum.isPassOrBack("PASS")).isFalse();
        assertThat(TaskStatusEnum.isPassOrBack("copy")).isFalse();
        assertThat(TaskStatusEnum.isPassOrBack(null)).isFalse();
    }

    @Test
    @DisplayName("办理人类型：设计器页签名称、存储前缀与查找")
    void taskAssigneeEnum() {
        assertThat(TaskAssigneeEnum.getAssigneeTypeList()).containsExactly("用户", "角色", "部门", "岗位", "SpEL表达式");
        assertThat(Arrays.stream(TaskAssigneeEnum.values()).map(TaskAssigneeEnum::getCode))
            .containsExactly("", "role:", "dept:", "post:", "");
        assertThat(TaskAssigneeEnum.fromDesc("角色")).isEqualTo(TaskAssigneeEnum.ROLE);
        assertThat(TaskAssigneeEnum.fromCode("post:")).isEqualTo(TaskAssigneeEnum.POST);
        assertThat(TaskAssigneeEnum.fromCode("")).isEqualTo(TaskAssigneeEnum.USER);
        assertThatThrownBy(() -> TaskAssigneeEnum.fromDesc("小组"))
            .isInstanceOf(ServiceException.class).hasMessage("未知的办理人类型: 小组");
        assertThatThrownBy(() -> TaskAssigneeEnum.fromCode("group:"))
            .isInstanceOf(ServiceException.class).hasMessage("未知的办理人类型代码: group:");
        assertThat(TaskAssigneeEnum.USER.needsDeptService()).isTrue();
        assertThat(TaskAssigneeEnum.DEPT.needsDeptService()).isTrue();
        assertThat(TaskAssigneeEnum.POST.needsDeptService()).isTrue();
        assertThat(TaskAssigneeEnum.ROLE.needsDeptService()).isFalse();
        assertThat(TaskAssigneeEnum.SPEL.needsDeptService()).isFalse();
        assertThat(TaskAssigneeEnum.isSpelExpression("${initiator}")).isTrue();
        assertThat(TaskAssigneeEnum.isSpelExpression("#{@bean.call()}")).isTrue();
        assertThat(TaskAssigneeEnum.isSpelExpression("role:1")).isFalse();
        assertThat(TaskAssigneeEnum.isSpelExpression(null)).isFalse();
    }

    @Test
    @DisplayName("流程用户类型：审批人 1、转办 2、委托 3、抄送 4")
    void taskAssigneeType() {
        assertThat(Arrays.stream(TaskAssigneeType.values()).map(TaskAssigneeType::getCode))
            .containsExactly("1", "2", "3", "4");
        assertThat(TaskAssigneeType.COPY.getDescription()).isEqualTo("待办任务的抄送人权限");
    }

    @Test
    @DisplayName("任务操作：委派、转办、加签、减签的编码与描述")
    void taskOperation() {
        assertThat(Arrays.stream(TaskOperationEnum.values()).map(TaskOperationEnum::getCode))
            .containsExactly("delegateTask", "transferTask", "addSignature", "reductionSignature");
        assertThat(Arrays.stream(TaskOperationEnum.values()).map(TaskOperationEnum::getDesc))
            .containsExactly("委派", "转办", "加签", "减签");
        assertThat(TaskOperationEnum.getByCode("addSignature")).isEqualTo(TaskOperationEnum.ADD_SIGNATURE);
        assertThat(TaskOperationEnum.getByCode("other")).isNull();
    }

    @Test
    @DisplayName("消息类型：站内信 1、邮箱 2、短信 3")
    void messageType() {
        assertThat(MessageTypeEnum.getByCode("1")).isEqualTo(MessageTypeEnum.SYSTEM_MESSAGE);
        assertThat(MessageTypeEnum.getByCode("2")).isEqualTo(MessageTypeEnum.EMAIL_MESSAGE);
        assertThat(MessageTypeEnum.getByCode("3")).isEqualTo(MessageTypeEnum.SMS_MESSAGE);
        assertThat(MessageTypeEnum.getByCode("9")).isNull();
        assertThat(MessageTypeEnum.SYSTEM_MESSAGE.getDesc()).isEqualTo("站内信");
    }

    @Test
    @DisplayName("节点扩展属性：按钮权限的选项与默认勾选；抄送对象、自定义参数没有固定选项")
    void nodeExtEnums() {
        List<String> values = Arrays.stream(ButtonPermissionEnum.values()).map(ButtonPermissionEnum::getValue).toList();
        assertThat(values).containsExactly("pop", "trust", "transfer", "copy", "back", "addSign", "subSign", "termination");
        assertThat(Arrays.stream(ButtonPermissionEnum.values()).filter(ButtonPermissionEnum::isSelected)
            .map(ButtonPermissionEnum::getValue)).containsExactly("copy", "back", "termination");
        assertThat(ButtonPermissionEnum.POP.getLabel()).isEqualTo("是否弹窗选人");
        assertThat(NodeExtEnum.class.isAssignableFrom(ButtonPermissionEnum.class)).isTrue();
        assertThat(NodeExtEnum.class.isAssignableFrom(CopySettingEnum.class)).isTrue();
        assertThat(NodeExtEnum.class.isAssignableFrom(VariablesEnum.class)).isTrue();
        assertThat(CopySettingEnum.values()).isEmpty();
        assertThat(VariablesEnum.values()).isEmpty();
    }

}
