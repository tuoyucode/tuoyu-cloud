package org.tuoyu.workflow.support;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.dromara.warm.flow.orm.entity.FlowDefinition;
import org.dromara.warm.flow.orm.entity.FlowHisTask;
import org.dromara.warm.flow.orm.entity.FlowInstance;
import org.dromara.warm.flow.orm.entity.FlowNode;
import org.dromara.warm.flow.orm.entity.FlowTask;
import org.dromara.warm.flow.orm.entity.FlowUser;
import org.tuoyu.workflow.domain.FlowCategory;
import org.tuoyu.workflow.domain.FlowInstanceBizExt;
import org.tuoyu.workflow.domain.FlowSpel;

/**
 * 登记实体的表信息：用 Lambda 条件构造器拼条件时需要（测试中 Mapper 是模拟对象，条件只构造、不执行）。
 *
 * @author tuoyu
 */
public final class Tables {

    private static volatile boolean registered;

    private Tables() {
    }

    public static synchronized void register() {
        if (registered) {
            return;
        }
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        for (Class<?> entity : new Class<?>[]{FlowCategory.class, FlowSpel.class, FlowInstanceBizExt.class,
            FlowDefinition.class, FlowNode.class, FlowInstance.class, FlowTask.class, FlowHisTask.class, FlowUser.class}) {
            if (TableInfoHelper.getTableInfo(entity) == null) {
                TableInfoHelper.initTableInfo(assistant, entity);
            }
        }
        registered = true;
    }

}
