package org.tuoyu.workflow.common.enums;

/**
 * 流程节点的扩展属性项。实现类是设计器中的一个配置项，类的简单名称就是保存在流程定义中的编码，不能改名
 *
 * @author tuoyu
 */
public interface NodeExtEnum {

    /**
     * @return 配置项在界面上的名称
     */
    String getLabel();

    /**
     * @return 配置项的值（按钮权限、字典值等）
     */
    String getValue();

    /**
     * @return 设计器中是否默认勾选
     */
    boolean isSelected();

}
