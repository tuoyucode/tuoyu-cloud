package org.tuoyu.workflow.api.event;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.cloud.bus.event.RemoteApplicationEvent;
import org.tuoyu.common.core.utils.SpringUtils;

import java.io.Serial;

/**
 * 删除流程实例事件：流程实例被删除时发布。业务模块收到后清理自己单据上的审批痕迹
 *
 * @author tuoyu
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ProcessDeleteEvent extends RemoteApplicationEvent {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 流程定义编码
     */
    private String flowCode;

    /**
     * 业务 ID
     */
    private String businessId;

    public ProcessDeleteEvent() {
        // 来源服务为本服务名，广播到全部服务；消息总线按服务名过滤自己的事件
        super(new Object(), SpringUtils.getApplicationName(), DEFAULT_DESTINATION_FACTORY.getDestination(null));
    }

}
