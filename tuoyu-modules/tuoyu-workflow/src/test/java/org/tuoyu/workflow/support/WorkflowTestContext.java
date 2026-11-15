package org.tuoyu.workflow.support;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.extra.spring.SpringUtil;
import org.dromara.warm.flow.core.FlowEngine;
import org.dromara.warm.flow.core.handler.PermissionHandler;
import org.dromara.warm.flow.core.json.JsonConvert;
import org.dromara.warm.flow.core.service.DefService;
import org.dromara.warm.flow.core.service.HisTaskService;
import org.dromara.warm.flow.core.service.InsService;
import org.dromara.warm.flow.core.service.NodeService;
import org.dromara.warm.flow.core.service.TaskService;
import org.dromara.warm.flow.core.service.UserService;
import org.dromara.warm.plugin.json.JsonConvertJackson3;
import org.mockito.MockedStatic;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.PayloadApplicationEvent;
import org.springframework.context.support.GenericApplicationContext;
import org.tuoyu.common.core.context.CurrentUser;
import org.tuoyu.common.core.context.UserContext;
import org.tuoyu.common.core.context.UserContextProvider;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

/**
 * 工作流测试的公共环境：
 * <ul>
 *     <li>Warm-Flow 引擎的服务（{@code FlowEngine} 的静态访问器）返回本类持有的模拟对象，与经构造器注入给被测类的是同一批对象；
 *     流程变量的 JSON 转换使用 Warm-Flow 的 Jackson 3 实现；</li>
 *     <li>当前用户经 {@link UserContext#setProvider} 提供；</li>
 *     <li>Sa-Token 的权限判断（{@code StpUtil.hasPermission}、{@code hasPermissionOr}）按 {@link #grant} 给出的权限码回答；</li>
 *     <li>Spring 容器（{@code SpringUtils}）中登记给定的 Bean，并记录经容器发布的事件。</li>
 * </ul>
 * 用完必须关闭（try-with-resources 或 {@code @AfterEach}）。
 *
 * @author tuoyu
 */
public final class WorkflowTestContext implements AutoCloseable {

    public final UserService userService = mock(UserService.class);
    public final InsService insService = mock(InsService.class);
    public final TaskService taskService = mock(TaskService.class);
    public final HisTaskService hisTaskService = mock(HisTaskService.class);
    public final NodeService nodeService = mock(NodeService.class);
    public final DefService defService = mock(DefService.class);
    public final PermissionHandler permissionHandler = mock(PermissionHandler.class);

    /**
     * 经 Spring 容器发布的事件（普通对象事件取其载荷）
     */
    public final List<Object> events = new CopyOnWriteArrayList<>();

    private final Set<String> permissions = new HashSet<>();
    private final MockedStatic<FlowEngine> engine;
    private final MockedStatic<StpUtil> stp;
    private final JsonConvert previousJson;
    private final UserContextProvider previousProvider;
    private final GenericApplicationContext spring;
    private static volatile WorkflowTestContext current;

    private volatile CurrentUser currentUser;

    /**
     * 当前打开的环境中的 Warm-Flow 服务：{@link ServiceFactory} 在测试没有给出这些类型的依赖时使用它们，
     * 使经构造器注入与经 {@code FlowEngine} 取得的是同一个模拟对象
     */
    static List<Object> currentDefaults() {
        WorkflowTestContext ctx = current;
        if (ctx == null) {
            return List.of();
        }
        return List.of(ctx.userService, ctx.insService, ctx.taskService, ctx.hisTaskService, ctx.nodeService,
            ctx.defService, ctx.permissionHandler);
    }

    private WorkflowTestContext(Object... beans) {
        current = this;
        previousJson = FlowEngine.jsonConvert;
        FlowEngine.jsonConvert = new JsonConvertJackson3();
        engine = mockStatic(FlowEngine.class);
        engine.when(FlowEngine::userService).thenReturn(userService);
        engine.when(FlowEngine::insService).thenReturn(insService);
        engine.when(FlowEngine::taskService).thenReturn(taskService);
        engine.when(FlowEngine::hisTaskService).thenReturn(hisTaskService);
        engine.when(FlowEngine::nodeService).thenReturn(nodeService);
        engine.when(FlowEngine::defService).thenReturn(defService);
        engine.when(FlowEngine::permissionHandler).thenReturn(permissionHandler);

        stp = mockStatic(StpUtil.class);
        stp.when(() -> StpUtil.hasPermission(anyString())).thenAnswer(inv -> permissions.contains(inv.<String>getArgument(0)));
        stp.when(() -> StpUtil.hasPermissionOr(any(String[].class))).thenAnswer(inv -> {
            for (Object p : inv.getArguments()) {
                if (p instanceof String[] array) {
                    if (Arrays.stream(array).anyMatch(permissions::contains)) {
                        return true;
                    }
                } else if (p instanceof String s && permissions.contains(s)) {
                    return true;
                }
            }
            return false;
        });

        previousProvider = UserContext.setProvider(() -> Optional.ofNullable(currentUser));

        spring = new GenericApplicationContext();
        // JsonUtils 在类加载时从容器取 JsonMapper
        spring.getBeanFactory().registerSingleton("jsonMapper", tools.jackson.databind.json.JsonMapper.builder().build());
        // BeanMapper 使用 mapstruct-plus 编译期生成的转换类
        spring.getBeanFactory().registerSingleton("converter", new io.github.linpeilie.Converter());
        // ValidatorUtils 从容器取校验器
        spring.getBeanFactory().registerSingleton("validator",
            jakarta.validation.Validation.buildDefaultValidatorFactory().getValidator());
        for (Object bean : beans) {
            registerBean(bean);
        }
        spring.addApplicationListener(event -> events.add(event instanceof PayloadApplicationEvent<?> payload
            ? payload.getPayload() : event));
        spring.refresh();
        new SpringUtil().setApplicationContext(spring);
    }

    /**
     * @param beans 登记到 Spring 容器中的 Bean（按类型查找）
     */
    public static WorkflowTestContext open(Object... beans) {
        return new WorkflowTestContext(beans);
    }

    private void registerBean(Object bean) {
        String name = bean.getClass().getName() + "#" + System.identityHashCode(bean);
        spring.getBeanFactory().registerSingleton(name, bean);
    }

    /**
     * 只用于生成 SQL 片段（例如 {@code findInSet}）的数据源：数据库类型为 MySQL，不执行任何语句。
     * 作为 Bean 传给 {@link #open}。
     */
    public static Object mysqlDataSource() {
        try {
            java.sql.DatabaseMetaData metaData = mock(java.sql.DatabaseMetaData.class);
            org.mockito.Mockito.when(metaData.getDatabaseProductName()).thenReturn("MySQL");
            java.sql.Connection connection = mock(java.sql.Connection.class);
            org.mockito.Mockito.when(connection.getMetaData()).thenReturn(metaData);
            javax.sql.DataSource dataSource = mock(javax.sql.DataSource.class);
            org.mockito.Mockito.when(dataSource.getConnection()).thenReturn(connection);
            com.baomidou.dynamic.datasource.DynamicRoutingDataSource routing =
                mock(com.baomidou.dynamic.datasource.DynamicRoutingDataSource.class);
            org.mockito.Mockito.when(routing.determineDataSource()).thenReturn(dataSource);
            org.mockito.Mockito.when(routing.getDataSource(org.mockito.ArgumentMatchers.any())).thenReturn(dataSource);
            return routing;
        } catch (java.sql.SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * 以普通用户登录
     */
    public WorkflowTestContext loginAs(long userId) {
        CurrentUser user = new CurrentUser();
        user.setUserId(userId);
        user.setDeptId(100L + userId);
        currentUser = user;
        return this;
    }

    /**
     * 以超级管理员登录（用户 ID 1）
     */
    public WorkflowTestContext loginAsSuperAdmin() {
        CurrentUser user = new CurrentUser();
        user.setUserId(1L);
        user.setSuperAdmin(true);
        currentUser = user;
        return this;
    }

    /**
     * 没有当前用户
     */
    public WorkflowTestContext logout() {
        currentUser = null;
        return this;
    }

    /**
     * 当前用户拥有这些权限码
     */
    public WorkflowTestContext grant(String... perms) {
        permissions.addAll(Arrays.asList(perms));
        return this;
    }

    /**
     * 只取某一类型的事件
     */
    public <E> List<E> events(Class<E> type) {
        return events.stream().filter(type::isInstance).map(type::cast).toList();
    }

    /**
     * 不是 Spring 自身生命周期的事件
     */
    public List<Object> businessEvents() {
        return events.stream().filter(e -> !(e instanceof ApplicationEvent)
            || e.getClass().getName().startsWith("org.tuoyu")).toList();
    }

    @Override
    public void close() {
        new SpringUtil().setApplicationContext(null);
        spring.close();
        UserContext.setProvider(previousProvider);
        stp.close();
        engine.close();
        FlowEngine.jsonConvert = previousJson;
        if (current == this) {
            current = null;
        }
    }

}
