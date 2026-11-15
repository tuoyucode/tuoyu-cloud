package org.tuoyu.workflow.api.event;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.cloud.bus.event.RemoteApplicationEvent;
import org.tuoyu.common.core.utils.SpringUtils;

import java.io.Serial;
import java.util.Map;

/**
 * 流程状态变化事件：流程实例的状态发生迁移（草稿、待审核、已完成、已撤销、已退回、已作废、已终止）时发布。
 * 业务模块按 {@code flowCode} 识别自己的流程，按 {@code businessId} 定位单据并推进状态
 *
 * @author tuoyu
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ProcessEvent extends RemoteApplicationEvent {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 流程定义编码
     */
    private String flowCode;

    /**
     * 流程实例 ID
     */
    private Long instanceId;

    /**
     * 业务 ID
     */
    private String businessId;

    /**
     * 实例当前节点类型
     */
    private Integer nodeType;

    /**
     * 实例当前节点编码
     */
    private String nodeCode;

    /**
     * 实例当前节点名称
     */
    private String nodeName;

    /**
     * 流程状态
     */
    private String status;

    /**
     * 办理参数
     */
    private Map<String, Object> params;

    /**
     * 是否申请人节点提交（草稿提交、退回后重新提交时为 true）
     */
    private Boolean submit;

    public ProcessEvent() {
        // 来源服务为本服务名，广播到全部服务；消息总线按服务名过滤自己的事件
        super(new Object(), SpringUtils.getApplicationName(), DEFAULT_DESTINATION_FACTORY.getDestination(null));
    }

}
