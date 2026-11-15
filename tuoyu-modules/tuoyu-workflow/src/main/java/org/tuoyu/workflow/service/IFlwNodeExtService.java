package org.tuoyu.workflow.service;

import org.tuoyu.workflow.domain.vo.NodeExtVo;

import java.util.Map;

/**
 * 流程节点扩展属性 服务层
 *
 * @author tuoyu
 */
public interface IFlwNodeExtService {

    /**
     * 解析节点扩展属性：按钮权限、抄送对象（转换为用户 ID）与自定义参数
     *
     * @param ext      节点扩展属性 JSON 数组
     * @param variable 流程变量（解析抄送对象中的表达式）
     * @return 解析结果，没有扩展属性时各字段为 null
     */
    NodeExtVo parseNodeExt(String ext, Map<String, Object> variable);

}
