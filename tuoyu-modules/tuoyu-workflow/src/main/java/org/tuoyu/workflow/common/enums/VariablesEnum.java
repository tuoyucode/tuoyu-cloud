package org.tuoyu.workflow.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 流程节点的自定义参数配置项：办理时向流程变量写入固定的键值对（形如 {@code key1=value1,key2=value2}）；
 * 类的简单名称就是保存在流程定义中的编码，不能改名
 *
 * @author tuoyu
 */
@Getter
@AllArgsConstructor
public enum VariablesEnum implements NodeExtEnum {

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
