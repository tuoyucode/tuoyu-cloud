package org.tuoyu.workflow.domain;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.tuoyu.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 流程分类对象 flow_category
 *
 * @author tuoyu
 */
@Data
@TableName("flow_category")
@EqualsAndHashCode(callSuper = true)
public class FlowCategory extends BaseEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 流程分类 ID
     */
    @TableId("category_id")
    private Long categoryId;

    /**
     * 父流程分类 ID
     */
    private Long parentId;

    /**
     * 祖级 ID，逗号分隔，根为 0
     */
    private String ancestors;

    /**
     * 流程分类名称
     */
    private String categoryName;

    /**
     * 显示顺序
     */
    private Long orderNum;

    /**
     * 删除标志（0存在 1删除）
     */
    @TableLogic
    private String delFlag;

    /**
     * 下级分类，不是表的列
     */
    @TableField(exist = false)
    private List<FlowCategory> children = new ArrayList<>();

}
