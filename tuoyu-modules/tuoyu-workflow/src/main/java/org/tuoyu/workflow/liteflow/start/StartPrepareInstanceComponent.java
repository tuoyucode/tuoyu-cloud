package org.tuoyu.workflow.liteflow.start;

import cn.hutool.core.lang.Dict;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.warm.flow.core.FlowEngine;
import org.dromara.warm.flow.core.entity.Definition;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.core.utils.StringUtils;
import org.tuoyu.common.json.utils.JsonUtils;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.constant.FlowConstant;
import org.tuoyu.workflow.domain.FlowInstanceBizExt;
import org.tuoyu.workflow.domain.context.StartProcessContext;

import java.util.Map;

/**
 * 新启动流程的准备：加载已发布的流程定义，读取流程定义扩展中的自动审批开关，
 * 业务扩展没有业务编码时生成一个并写回
 *
 * @author tuoyu
 */
@LiteflowComponent("startPrepareInstance")
@ConditionalOnEnable
public class StartPrepareInstanceComponent extends NodeComponent {

    @Override
    public void process() {
        StartProcessContext context = getContextBean(StartProcessContext.class);
        String flowCode = context.getStartProcessBo().getFlowCode();
        Definition definition = FlowEngine.defService().getPublishByFlowCode(flowCode);
        if (definition == null) {
            throw new ServiceException("流程【" + flowCode + "】未发布，请先在流程设计器中发布流程定义");
        }
        context.setDefinition(definition);
        Map<String, Object> variables = context.getVariables();
        variables.put(FlowConstant.AUTO_PASS, autoPass(definition));
        FlowInstanceBizExt bizExt = context.getBizExt();
        if (StringUtils.isBlank(bizExt.getBusinessCode())) {
            bizExt.setBusinessCode(String.valueOf(System.currentTimeMillis()));
        }
        variables.put(FlowConstant.BUSINESS_CODE, bizExt.getBusinessCode());
    }

    /**
     * 自动审批开关保存在流程定义扩展（JSON 对象）的 autoPass 项中
     */
    private boolean autoPass(Definition definition) {
        Dict ext = JsonUtils.parseMap(definition.getExt());
        return ext != null && Boolean.TRUE.equals(ext.getBool(FlowConstant.AUTO_PASS));
    }

}
