package org.tuoyu.workflow.liteflow.start;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.dromara.warm.flow.orm.mapper.FlowInstanceMapper;
import org.tuoyu.common.core.context.CurrentUser;
import org.tuoyu.common.core.context.UserContext;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.core.utils.StringUtils;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.constant.FlowConstant;
import org.tuoyu.workflow.domain.bo.StartProcessBo;
import org.tuoyu.workflow.domain.context.StartProcessContext;

import java.util.Map;

/**
 * 启动流程的第一步：校验业务 ID，把请求整理为业务 ID、流程变量与业务扩展，
 * 写入发起人与业务 ID 变量，并按业务 ID 查询已有实例（决定走续提交还是新启动）
 *
 * @author tuoyu
 */
@RequiredArgsConstructor
@LiteflowComponent("startPrepareRequest")
@ConditionalOnEnable
public class StartPrepareRequestComponent extends NodeComponent {

    private final FlowInstanceMapper flowInstanceMapper;

    @Override
    public void process() {
        StartProcessContext context = getContextBean(StartProcessContext.class);
        StartProcessBo request = context.getStartProcessBo();
        if (StringUtils.isBlank(request.getBusinessId())) {
            throw new ServiceException("启动工作流时必须包含业务ID");
        }
        context.setBusinessId(request.getBusinessId());
        context.setVariables(request.getVariables());
        context.setBizExt(request.getBizExt());
        Map<String, Object> variables = context.getVariables();
        variables.put(FlowConstant.INITIATOR, UserContext.userIdString());
        variables.put(FlowConstant.INITIATOR_DEPT_ID,
            UserContext.current().map(CurrentUser::getDeptId).orElse(null));
        variables.put(FlowConstant.BUSINESS_ID, context.getBusinessId());
        context.setExistingInstance(flowInstanceMapper.selectOne(Wrappers.lambdaQuery(FlowInstance.class)
            .eq(FlowInstance::getBusinessId, context.getBusinessId())));
    }

}
