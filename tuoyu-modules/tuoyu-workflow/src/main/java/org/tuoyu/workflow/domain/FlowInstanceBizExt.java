package org.tuoyu.workflow.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.tuoyu.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;
import java.io.Serializable;

/**
 * 流程实例的业务扩展信息对象 flow_instance_biz_ext：业务单据的编码与标题，各业务页面的列表直接展示
 *
 * @author tuoyu
 */
@Data
@TableName("flow_instance_biz_ext")
@EqualsAndHashCode(callSuper = true)
public class FlowInstanceBizExt extends BaseEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID
     */
    @TableId("id")
    private Long id;

    /**
     * 流程实例 ID
     */
    private Long instanceId;

    /**
     * 业务 ID
     */
    private String businessId;

    /**
     * 业务编码
     */
    private String businessCode;

    /**
     * 业务标题
     */
    private String businessTitle;

    /**
     * 删除标志（0存在 1删除）
     */
    @TableLogic
    private String delFlag;

}
