package org.tuoyu.common.satoken.domain;

import org.tuoyu.common.core.context.AuthDomainTenantBinder;
import org.tuoyu.common.core.context.ContextPropagator;

import java.util.concurrent.atomic.AtomicReference;

/**
 * 当前请求的登录域上下文：登录校验通过后由过滤器写入（域标识、该域的登录主体、解析出的可信租户
 * 与租户上下文的作用域），请求结束时关闭并清理；跨线程随 {@code ContextPropagators} 透传。
 * <p>
 * 后台默认域不写入本上下文（后台继续用 core 的 {@code UserContext}）；其他域（例如消费者域）的业务代码
 * 从这里读取当前主体与租户。框架不解释域内的身份含义，业务模块自己把 loginId 映射为自己的领域对象。
 *
 * @author tuoyu
 */
public final class AuthDomainContext implements ContextPropagator {

    private static final ThreadLocal<Frame> CURRENT = new ThreadLocal<>();

    private static final String KEY_TYPE = "authDomain.type";

    private static final String KEY_LOGIN_ID = "authDomain.loginId";

    private static final String KEY_TENANT_ID = "authDomain.tenantId";

    private AuthDomainContext() {
    }

    /**
     * 写入当前域（登录校验通过后调用）。租户上下文的作用域随本上下文保存，请求结束清理时关闭
     *
     * @param type        域标识
     * @param loginId     该域的登录主体
     * @param tenantId    解析出的可信租户，可以为 null（该请求没有租户上下文）
     * @param tenantScope 租户上下文的作用域（{@code AuthDomainTenantBinder.bind} 返回），可以为 null
     */
    public static void set(String type, String loginId, String tenantId, AutoCloseable tenantScope) {
        CURRENT.set(new Frame(type, loginId, tenantId, new AtomicReference<>(tenantScope)));
    }

    /**
     * @return 当前域标识；没有时为 null（默认域或不在请求中）
     */
    public static String type() {
        Frame frame = CURRENT.get();
        return frame == null ? null : frame.type();
    }

    /**
     * @return 当前域的登录主体；没有时为 null
     */
    public static String loginId() {
        Frame frame = CURRENT.get();
        return frame == null ? null : frame.loginId();
    }

    /**
     * @return 当前域解析出的可信租户；没有时为 null
     */
    public static String tenantId() {
        Frame frame = CURRENT.get();
        return frame == null ? null : frame.tenantId();
    }

    /**
     * 清理当前线程的域上下文（请求结束、异常结束都调用）：先关闭租户上下文的作用域，再移除。
     * 作用域关闭失败按关闭成功处理（租户状态在下一个请求进入时重建，不阻塞响应）
     */
    public static void clear() {
        Frame frame = CURRENT.get();
        if (frame == null) {
            return;
        }
        CURRENT.remove();
        AtomicReference<AutoCloseable> scopeRef = frame.tenantScope();
        // 透传恢复出的 Frame 不持有作用域（作用域由发起线程持有），此时引用为 null
        if (scopeRef == null) {
            return;
        }
        AutoCloseable scope = scopeRef.get();
        if (scope != null) {
            try {
                scope.close();
            } catch (RuntimeException | Error e) {
                throw e;
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
            scopeRef.set(null);
        }
    }

    /**
     * @return 域上下文的透传实现（注册为 Spring Bean 后随 @Async、虚拟线程与跨服务调用恢复）
     */
    public static ContextPropagator propagator() {
        return new AuthDomainContext();
    }

    @Override
    public String name() {
        return "登录域";
    }

    @Override
    public java.util.Map<String, String> capture() {
        Frame frame = CURRENT.get();
        if (frame == null) {
            return java.util.Map.of();
        }
        java.util.Map<String, String> values = new java.util.LinkedHashMap<>();
        values.put(KEY_TYPE, frame.type());
        values.put(KEY_LOGIN_ID, frame.loginId());
        if (frame.tenantId() != null) {
            values.put(KEY_TENANT_ID, frame.tenantId());
        }
        return java.util.Collections.unmodifiableMap(values);
    }

    @Override
    public ContextPropagator.Scope restore(java.util.Map<String, String> values) {
        String type = values.get(KEY_TYPE);
        if (type == null) {
            return ContextPropagator.Scope.NOOP;
        }
        Frame previous = CURRENT.get();
        // 恢复不带租户作用域：作用域由发起线程持有并在其请求结束时关闭
        CURRENT.set(new Frame(type, values.get(KEY_LOGIN_ID), values.get(KEY_TENANT_ID), new AtomicReference<>(null)));
        return () -> {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        };
    }

    /**
     * 当前域
     *
     * @param type        域标识
     * @param loginId     该域的登录主体
     * @param tenantId    解析出的可信租户，可以为 null
     * @param tenantScope 租户上下文的作用域，可空引用，清理时关闭
     */
    private record Frame(String type, String loginId, String tenantId,
                         AtomicReference<AutoCloseable> tenantScope) {
    }

}
