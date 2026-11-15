package org.tuoyu.workflow.support;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;

import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

/**
 * 单独执行 LiteFlow 节点：节点按规格经 {@code getContextBean(上下文类型.class)} 取链路上下文，
 * 这里把它替换为给定的上下文对象（节点类自身的逻辑原样执行）。
 *
 * @author tuoyu
 */
public final class LiteFlowNodes {

    private LiteFlowNodes() {
    }

    /**
     * @param node    节点（由构造器创建）
     * @param context 链路上下文
     * @return 使用该上下文的节点
     */
    public static <N extends NodeComponent> N withContext(N node, Object context) {
        N spied = spy(node);
        doReturn(context).when(spied).getContextBean(context.getClass());
        doReturn(context).when(spied).getFirstContextBean();
        return spied;
    }

    /**
     * @return 节点类上声明的 LiteFlow 节点 ID
     */
    public static String nodeId(Class<? extends NodeComponent> type) {
        LiteflowComponent annotation = type.getAnnotation(LiteflowComponent.class);
        return annotation == null ? null : (annotation.value().isEmpty() ? annotation.id() : annotation.value());
    }

}
