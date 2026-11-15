package org.tuoyu.workflow.api.event;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.cloud.bus.event.RemoteApplicationEvent;
import org.tuoyu.common.core.utils.SpringUtils;

import java.io.Serial;
import java.util.Map;

/**
 * 新任务事件：工作流为每个新生成的任务发布它。保留为扩展点，目前框架内没有接收方，
 * 业务模块可以按需接收（例如待办推送）
 *
 * @author tuoyu
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ProcessTaskEvent extends RemoteApplicationEvent {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 流程定义编码
     */
    private String flowCode;

    /**
     * 新任务的节点类型
     */
    private Integer nodeType;

    /**
     * 新任务的节点编码
     */
    private String nodeCode;

    /**
     * 新任务的节点名称
     */
    private String nodeName;

    /**
     * 新任务 ID
     */
    private Long taskId;

    /**
     * 流程实例 ID
     */
    private Long instanceId;

    /**
     * 业务 ID
     */
    private String businessId;

    /**
     * 流程状态（取实例的）
     */
    private String status;

    /**
     * 办理参数
     */
    private Map<String, Object> params;

    public ProcessTaskEvent() {
        // 来源服务为本服务名，广播到全部服务；消息总线按服务名过滤自己的事件
        super(new Object(), SpringUtils.getApplicationName(), DEFAULT_DESTINATION_FACTORY.getDestination(null));
    }

}
