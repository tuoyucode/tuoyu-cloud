package org.tuoyu.workflow.service.impl;

import org.dromara.warm.flow.ui.vo.NodeExt;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.tuoyu.system.api.RemoteDictService;
import org.tuoyu.workflow.domain.vo.ButtonPermissionVo;
import org.tuoyu.workflow.domain.vo.NodeExtVo;
import org.tuoyu.workflow.support.ServiceFactory;
import org.tuoyu.workflow.support.WorkflowTestContext;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("流程节点扩展属性：设计器的配置项与运行时解析")
class FlwNodeExtServiceContractTest {

    private WorkflowTestContext ctx;
    private FlwNodeExtServiceImpl service;

    @BeforeEach
    void setUp() {
        ctx = WorkflowTestContext.open().loginAs(7L);
        service = ServiceFactory.create(FlwNodeExtServiceImpl.class, mock(RemoteDictService.class));
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    @Test
    @DisplayName("设计器的扩展页签：基础设置（抄送对象、自定义参数）与权限（按钮权限）")
    void nodeExtTabs() {
        List<NodeExt> tabs = service.getNodeExt();
        assertThat(tabs).extracting(NodeExt::getCode).containsExactly("wf_basic_tab", "wf_button_tab");
        assertThat(tabs).extracting(NodeExt::getName).containsExactly("基础设置", "权限");
        assertThat(tabs).extracting(NodeExt::getType).containsExactly(1, 2);

        List<NodeExt.ChildNode> basic = tabs.get(0).getChilds();
        assertThat(basic).extracting(NodeExt.ChildNode::getCode).containsExactly("CopySettingEnum", "VariablesEnum");
        NodeExt.ChildNode copy = basic.get(0);
        assertThat(copy.getLabel()).isEqualTo("抄送对象");
        assertThat(copy.getType()).isEqualTo(5);
        assertThat(copy.isMust()).isFalse();
        assertThat(copy.isMultiple()).isFalse();
        assertThat(copy.getDesc()).isEqualTo("设置该节点的抄送办理人");
        assertThat(copy.getDict()).isEmpty();
        NodeExt.ChildNode variables = basic.get(1);
        assertThat(variables.getLabel()).isEqualTo("自定义参数");
        assertThat(variables.getType()).isEqualTo(2);
        assertThat(variables.isMultiple()).isFalse();
        assertThat(variables.getDesc()).isEqualTo("节点执行时可设置自定义参数，多个参数以逗号分隔，如：key1=value1,key2=value2");

        NodeExt.ChildNode buttons = tabs.get(1).getChilds().getFirst();
        assertThat(buttons.getCode()).isEqualTo("ButtonPermissionEnum");
        assertThat(buttons.getLabel()).isEqualTo("权限按钮");
        assertThat(buttons.getType()).isEqualTo(4);
        assertThat(buttons.isMultiple()).isTrue();
        assertThat(buttons.getDesc()).isEqualTo("控制该节点的按钮权限");
        assertThat(buttons.getDict()).extracting(NodeExt.DictItem::getValue)
            .containsExactly("pop", "trust", "transfer", "copy", "back", "addSign", "subSign", "termination");
        assertThat(buttons.getDict()).filteredOn(NodeExt.DictItem::isSelected).extracting(NodeExt.DictItem::getValue)
            .containsExactly("copy", "back", "termination");
        assertThat(buttons.getDict().getFirst().getLabel()).isEqualTo("是否弹窗选人");
    }

    @Test
    @DisplayName("解析：按钮权限按枚举顺序列出全部按钮并标出勾选的；自定义参数只取 key=value 形式的项；抄送对象转为用户 ID")
    void parse() {
        when(ctx.permissionHandler.convertPermissions(anyList())).thenReturn(List.of("1", "5", "5"));
        String ext = "[{\"code\":\"ButtonPermissionEnum\",\"value\":\"back,termination\"},"
            + "{\"code\":\"CopySettingEnum\",\"value\":\"1,role:2\"},"
            + "{\"code\":\"VariablesEnum\",\"value\":\"k1=v1,k2=v2,bad,k1=v3\"},"
            + "{\"code\":\"UnknownEnum\",\"value\":\"x\"}]";

        NodeExtVo vo = service.parseNodeExt(ext, new HashMap<>());

        assertThat(vo.getButtonPermissions()).extracting(ButtonPermissionVo::getCode)
            .containsExactly("pop", "trust", "transfer", "copy", "back", "addSign", "subSign", "termination");
        assertThat(vo.getButtonPermissions()).filteredOn(ButtonPermissionVo::getShow).extracting(ButtonPermissionVo::getCode)
            .containsExactly("back", "termination");
        assertThat(vo.getVariables()).isEqualTo(Map.of("k1", "v1", "k2", "v2"));
        assertThat(vo.getCopySettings()).containsExactlyInAnyOrder("1", "5");
        verify(ctx.permissionHandler).convertPermissions(List.of("1", "role:2"));
    }

    @Test
    @DisplayName("解析：没有扩展属性时各项为 null")
    void parseEmpty() {
        for (String ext : new String[]{null, "", "[]"}) {
            NodeExtVo vo = service.parseNodeExt(ext, Map.of());
            assertThat(vo.getButtonPermissions()).as(String.valueOf(ext)).isNull();
            assertThat(vo.getCopySettings()).as(String.valueOf(ext)).isNull();
            assertThat(vo.getVariables()).as(String.valueOf(ext)).isNull();
        }
    }

}
