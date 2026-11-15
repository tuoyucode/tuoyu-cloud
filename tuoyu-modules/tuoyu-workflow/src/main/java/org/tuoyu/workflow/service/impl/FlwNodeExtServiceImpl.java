package org.tuoyu.workflow.service.impl;

import cn.hutool.core.lang.Dict;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.warm.flow.core.FlowEngine;
import org.dromara.warm.flow.core.utils.ExpressionUtil;
import org.dromara.warm.flow.ui.service.NodeExtService;
import org.dromara.warm.flow.ui.vo.NodeExt;
import org.springframework.stereotype.Service;
import org.tuoyu.common.core.utils.StringUtils;
import org.tuoyu.common.json.utils.JsonUtils;
import org.tuoyu.system.api.RemoteDictService;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.enums.ButtonPermissionEnum;
import org.tuoyu.workflow.common.enums.CopySettingEnum;
import org.tuoyu.workflow.common.enums.NodeExtEnum;
import org.tuoyu.workflow.common.enums.VariablesEnum;
import org.tuoyu.workflow.domain.vo.ButtonPermissionVo;
import org.tuoyu.workflow.domain.vo.NodeExtVo;
import org.tuoyu.workflow.service.IFlwNodeExtService;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 流程节点扩展属性：给设计器提供“基础设置”与“权限”两个页签，运行时把节点 ext 中的 JSON 解析为
 * 按钮权限、抄送对象与自定义参数。抄送对象中可以写表达式（如 #{@spelRuleComponent.selectDeptLeaderById(#initiatorDeptId)}），
 * 与普通用户、角色标识混用，按外层逗号拆分
 *
 * @author tuoyu
 */
@ConditionalOnEnable
@Slf4j
@RequiredArgsConstructor
@Service
public class FlwNodeExtServiceImpl implements NodeExtService, IFlwNodeExtService {

    private final RemoteDictService remoteDictService;

    /**
     * 设计器的扩展页签
     */
    @Override
    public List<NodeExt> getNodeExt() {
        List<NodeExt> tabs = new ArrayList<>(2);
        NodeExt basicTab = new NodeExt();
        basicTab.setCode("wf_basic_tab");
        basicTab.setName("基础设置");
        basicTab.setType(1);
        basicTab.setChilds(List.of(
            childNode(CopySettingEnum.class.getSimpleName(), "抄送对象", 5, false, false, "设置该节点的抄送办理人",
                dictItems(CopySettingEnum.values())),
            childNode(VariablesEnum.class.getSimpleName(), "自定义参数", 2, false, false,
                "节点执行时可设置自定义参数，多个参数以逗号分隔，如：key1=value1,key2=value2",
                dictItems(VariablesEnum.values()))));
        tabs.add(basicTab);
        NodeExt buttonTab = new NodeExt();
        buttonTab.setCode("wf_button_tab");
        buttonTab.setName("权限");
        buttonTab.setType(2);
        buttonTab.setChilds(List.of(
            childNode(ButtonPermissionEnum.class.getSimpleName(), "权限按钮", 4, false, true, "控制该节点的按钮权限",
                dictItems(ButtonPermissionEnum.values()))));
        tabs.add(buttonTab);
        return tabs;
    }

    /**
     * 解析节点扩展属性
     */
    @Override
    public NodeExtVo parseNodeExt(String ext, Map<String, Object> variable) {
        NodeExtVo nodeExtVo = new NodeExtVo();
        List<Dict> items = JsonUtils.parseArrayMap(ext);
        if (items == null || items.isEmpty()) {
            return nodeExtVo;
        }
        for (Dict item : items) {
            String code = item.getStr("code");
            String value = item.getStr("value");
            if (ButtonPermissionEnum.class.getSimpleName().equals(code)) {
                nodeExtVo.setButtonPermissions(parseButtonPermissions(value));
            } else if (CopySettingEnum.class.getSimpleName().equals(code)) {
                nodeExtVo.setCopySettings(parseCopySettings(value, variable));
            } else if (VariablesEnum.class.getSimpleName().equals(code)) {
                nodeExtVo.setVariables(parseVariables(value));
            } else {
                log.warn("节点扩展属性 code={} 不受支持，已忽略", code);
            }
        }
        return nodeExtVo;
    }

    /**
     * 按钮权限：按枚举顺序列出全部按钮并标出勾选的
     */
    private List<ButtonPermissionVo> parseButtonPermissions(String value) {
        Set<String> selected = StringUtils.str2Set(value, ",");
        List<ButtonPermissionVo> permissions = new ArrayList<>(ButtonPermissionEnum.values().length);
        for (ButtonPermissionEnum button : ButtonPermissionEnum.values()) {
            permissions.add(new ButtonPermissionVo(button.getValue(), selected.contains(button.getValue())));
        }
        return permissions;
    }

    /**
     * 抄送对象：每段求值后展开、去重（保持顺序），再统一转换为用户 ID
     */
    private Set<String> parseCopySettings(String value, Map<String, Object> variable) {
        List<String> permissions = new ArrayList<>();
        for (String segment : splitByOuterComma(value)) {
            List<String> evaluated = ExpressionUtil.evalVariable(segment, variable);
            if (evaluated == null) {
                continue;
            }
            for (String permission : evaluated) {
                if (permission != null && !permissions.contains(permission)) {
                    permissions.add(permission);
                }
            }
        }
        if (permissions.isEmpty()) {
            return new HashSet<>();
        }
        return new HashSet<>(FlowEngine.permissionHandler().convertPermissions(permissions));
    }

    /**
     * 自定义参数：只取 key=value 形式的段，同一键取第一个
     */
    private Map<String, String> parseVariables(String value) {
        Map<String, String> variables = new HashMap<>();
        if (StringUtils.isBlank(value)) {
            return variables;
        }
        for (String segment : value.split(",")) {
            String[] pair = segment.split("=", -1);
            if (pair.length == 2) {
                variables.putIfAbsent(pair[0].trim(), pair[1].trim());
            }
        }
        return variables;
    }

    /**
     * 按外层逗号拆分：#{…} 表达式内部（含嵌套的 {}）与表达式内的字符串常量（'…' 或 "…"）中的逗号不拆分
     */
    private static List<String> splitByOuterComma(String value) {
        List<String> segments = new ArrayList<>();
        if (StringUtils.isBlank(value)) {
            return segments;
        }
        StringBuilder current = new StringBuilder();
        int braceDepth = 0;
        char quote = 0;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (quote != 0) {
                current.append(c);
                if (c == quote) {
                    quote = 0;
                }
                continue;
            }
            if (c == '\'' || c == '"') {
                quote = c;
                current.append(c);
                continue;
            }
            if (braceDepth > 0) {
                current.append(c);
                if (c == '{') {
                    braceDepth++;
                } else if (c == '}') {
                    braceDepth--;
                }
                continue;
            }
            if (c == '#' && i + 1 < value.length() && value.charAt(i + 1) == '{') {
                braceDepth = 1;
                current.append(c);
                continue;
            }
            if (c == ',') {
                addTrimmed(segments, current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        addTrimmed(segments, current.toString());
        return segments;
    }

    private static void addTrimmed(List<String> segments, String segment) {
        String trimmed = segment.trim();
        if (!trimmed.isEmpty()) {
            segments.add(trimmed);
        }
    }

    /**
     * 设计器子项；code 为枚举类的简单名称（保存在流程定义中）
     */
    private NodeExt.ChildNode childNode(String code, String label, int type, boolean must, boolean multiple,
                                        String description, List<NodeExt.DictItem> dictItems) {
        NodeExt.ChildNode child = new NodeExt.ChildNode();
        child.setCode(code);
        child.setLabel(label);
        child.setType(type);
        child.setMust(must);
        child.setMultiple(multiple);
        child.setDesc(description);
        child.setDict(dictItems);
        return child;
    }

    /**
     * 枚举的全部常量转为设计器的选项（声明顺序，没有常量时为空列表）
     */
    private List<NodeExt.DictItem> dictItems(NodeExtEnum[] constants) {
        List<NodeExt.DictItem> items = new ArrayList<>(constants.length);
        for (NodeExtEnum constant : constants) {
            items.add(new NodeExt.DictItem(constant.getLabel(), constant.getValue(), constant.isSelected()));
        }
        return items;
    }

}
