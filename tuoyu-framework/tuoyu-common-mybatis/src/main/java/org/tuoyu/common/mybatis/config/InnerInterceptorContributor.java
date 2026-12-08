package org.tuoyu.common.mybatis.config;

import com.baomidou.mybatisplus.extension.plugins.inner.InnerInterceptor;

/**
 * 业务模块贡献的 MyBatis-Plus 内部拦截器：实现注册为 Spring Bean 即被加入 SQL 拦截器链，
 * 位置在租户拦截器之后、数据权限与分页之前（多个贡献者按 {@code @Order} 排序）。
 * <p>
 * 排在租户之后，贡献的拦截器（例如按店铺隔离的 SQL 改写）基于租户过滤后的范围工作；
 * 排在分页之前，分页的统计语句同样带有它改写的条件。
 *
 * @author tuoyu
 */
@FunctionalInterface
public interface InnerInterceptorContributor {

    /**
     * @return 贡献给拦截器链的内部拦截器
     */
    InnerInterceptor interceptor();

}
