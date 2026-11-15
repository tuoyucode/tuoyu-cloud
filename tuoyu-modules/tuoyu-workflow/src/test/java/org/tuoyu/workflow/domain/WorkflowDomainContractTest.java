package org.tuoyu.workflow.domain;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.tuoyu.common.core.validate.OnCreate;
import org.tuoyu.common.core.validate.OnUpdate;
import org.tuoyu.workflow.api.domain.RemoteCompleteTask;
import org.tuoyu.workflow.api.domain.RemoteStartProcess;
import org.tuoyu.workflow.domain.bo.BackProcessBo;
import org.tuoyu.workflow.domain.bo.CompleteTaskBo;
import org.tuoyu.workflow.domain.bo.FlowCategoryBo;
import org.tuoyu.workflow.domain.bo.FlowNextNodeBo;
import org.tuoyu.workflow.domain.bo.FlowSpelBo;
import org.tuoyu.workflow.domain.bo.StartProcessBo;
import org.tuoyu.workflow.domain.bo.TaskOperationBo;
import org.tuoyu.workflow.domain.vo.ButtonPermissionVo;
import org.tuoyu.workflow.domain.vo.FlowCopyVo;
import org.tuoyu.workflow.domain.vo.FlowHisTaskVo;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("工作流请求、响应对象")
class WorkflowDomainContractTest {

    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = FACTORY.getValidator();

    @AfterAll
    static void close() {
        FACTORY.close();
    }

    private static Set<String> messages(Object bean, Class<?>... groups) {
        return VALIDATOR.validate(bean, groups).stream().map(ConstraintViolation::getMessage).collect(Collectors.toSet());
    }

    private static Map<String, Object> withNullEntry() {
        Map<String, Object> map = new HashMap<>();
        map.put("amount", 100);
        map.put("empty", null);
        return map;
    }

    @Test
    @DisplayName("办理、退回、启动的流程变量：没有时创建并保留同一个 Map；取出时去掉值为 null 的项")
    void variablesAreCreatedOnceAndNullValuesDropped() {
        CompleteTaskBo complete = new CompleteTaskBo();
        Map<String, Object> created = complete.getVariables();
        assertThat(created).isEmpty();
        created.put("a", 1);
        assertThat(complete.getVariables()).isSameAs(created).containsEntry("a", 1);
        complete.setVariables(withNullEntry());
        assertThat(complete.getVariables()).containsOnlyKeys("amount");

        BackProcessBo back = new BackProcessBo();
        assertThat(back.getVariables()).isSameAs(back.getVariables());
        back.setVariables(withNullEntry());
        assertThat(back.getVariables()).containsOnlyKeys("amount");

        StartProcessBo start = new StartProcessBo();
        assertThat(start.getVariables()).isSameAs(start.getVariables());
        start.setVariables(withNullEntry());
        assertThat(start.getVariables()).containsOnlyKeys("amount");

        RemoteCompleteTask remoteComplete = new RemoteCompleteTask();
        assertThat(remoteComplete.getVariables()).isSameAs(remoteComplete.getVariables());
        remoteComplete.setVariables(withNullEntry());
        assertThat(remoteComplete.getVariables()).containsOnlyKeys("amount");

        RemoteStartProcess remoteStart = new RemoteStartProcess();
        assertThat(remoteStart.getVariables()).isSameAs(remoteStart.getVariables());
        remoteStart.setVariables(withNullEntry());
        assertThat(remoteStart.getVariables()).containsOnlyKeys("amount");
    }

    @Test
    @DisplayName("查询下一节点的变量：没有时每次返回新的空 Map（不保留）；有时去掉值为 null 的项")
    void nextNodeVariables() {
        FlowNextNodeBo bo = new FlowNextNodeBo();
        bo.getVariables().put("a", 1);
        assertThat(bo.getVariables()).isEmpty();
        bo.setVariables(withNullEntry());
        assertThat(bo.getVariables()).containsOnlyKeys("amount");
    }

    @Test
    @DisplayName("启动参数的业务扩展信息：没有时创建并保留")
    void bizExtIsCreatedOnce() {
        StartProcessBo bo = new StartProcessBo();
        FlowInstanceBizExt bizExt = bo.getBizExt();
        assertThat(bizExt).isNotNull();
        assertThat(bo.getBizExt()).isSameAs(bizExt);

        RemoteStartProcess remote = new RemoteStartProcess();
        assertThat(remote.getBizExt()).isNotNull().isSameAs(remote.getBizExt());
    }

    @Test
    @DisplayName("历史任务视图：同时有创建、更新时间时计算运行时长；协作方式同时给出名称")
    void hisTaskVoDerivedFields() {
        FlowHisTaskVo vo = new FlowHisTaskVo();
        vo.setCreateTime(LocalDateTime.of(2026, 1, 1, 10, 0, 0));
        assertThat(vo.getRunDuration()).isNull();
        vo.setUpdateTime(LocalDateTime.of(2026, 1, 1, 11, 1, 1));
        assertThat(vo.getRunDuration()).isEqualTo("1小时1分1秒");

        FlowHisTaskVo reversed = new FlowHisTaskVo();
        reversed.setUpdateTime(LocalDateTime.of(2026, 1, 2, 10, 0, 0));
        reversed.setCreateTime(LocalDateTime.of(2026, 1, 1, 10, 0, 0));
        assertThat(reversed.getRunDuration()).isEqualTo("1天");

        vo.setCooperateType(2);
        assertThat(vo.getCooperateType()).isEqualTo(2);
        assertThat(vo.getCooperateTypeName()).isEqualTo("转办");
        vo.setCooperateType(5);
        assertThat(vo.getCooperateTypeName()).isEqualTo("票签");
    }

    @Test
    @DisplayName("抄送人视图、按钮权限视图的构造器")
    void voConstructors() {
        FlowCopyVo copy = new FlowCopyVo(5L);
        assertThat(copy.getUserId()).isEqualTo(5L);
        assertThat(copy.getNickName()).isNull();

        ButtonPermissionVo button = new ButtonPermissionVo("back", true);
        assertThat(button.getCode()).isEqualTo("back");
        assertThat(button.getShow()).isTrue();
        assertThat(button.getValue()).isNull();
        assertThat(new ButtonPermissionVo().getCode()).isNull();
    }

    @Test
    @DisplayName("请求体的必填约束与分组")
    void validationGroups() {
        assertThat(messages(new StartProcessBo(), OnCreate.class)).containsExactlyInAnyOrder("业务ID不能为空", "流程定义编码不能为空");
        assertThat(messages(new StartProcessBo())).isEmpty();
        assertThat(messages(new CompleteTaskBo(), OnCreate.class)).containsExactly("任务id不能为空");
        assertThat(messages(new BackProcessBo(), OnCreate.class)).containsExactly("任务ID不能为空");

        TaskOperationBo operation = new TaskOperationBo();
        assertThat(messages(operation)).containsExactly("任务id不能为空");
        assertThat(messages(operation, OnCreate.class)).containsExactly("委派/转办人id不能为空");
        assertThat(messages(operation, OnUpdate.class)).containsExactly("加签/减签id不能为空");

        assertThat(messages(new FlowCategoryBo(), OnCreate.class))
            .containsExactlyInAnyOrder("父流程分类id不能为空", "流程分类名称不能为空");
        assertThat(messages(new FlowCategoryBo(), OnUpdate.class))
            .containsExactlyInAnyOrder("流程分类ID不能为空", "父流程分类id不能为空", "流程分类名称不能为空");

        assertThat(messages(new FlowSpelBo(), OnCreate.class))
            .containsExactlyInAnyOrder("预览spel值不能为空", "状态（0正常 1停用）不能为空");
        assertThat(messages(new FlowSpelBo(), OnUpdate.class))
            .containsExactlyInAnyOrder("预览spel值不能为空", "状态（0正常 1停用）不能为空");
    }

}
