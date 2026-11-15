package org.tuoyu.workflow.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 流程节点的抄送对象配置项。选项由办理人选择器动态给出，没有固定常量；
 * 类的简单名称就是保存在流程定义中的编码，不能改名
 *
 * @author tuoyu
 */
@Getter
@AllArgsConstructor
public enum CopySettingEnum implements NodeExtEnum {

    ;

    /**
     * 选项名称
     */
    private final String label;

    /**
     * 选项的值
     */
    private final String value;

    /**
     * 设计器中是否默认勾选
     */
    private final boolean selected;

}
