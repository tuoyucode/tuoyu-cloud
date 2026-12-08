package org.tuoyu.common.satoken.domain;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 一个登录域的路由声明（META-INF/tuoyu/auth-domains/{type}.yml，文件名与 type 一致）：
 * <ul>
 *     <li>{@code type}：域标识，即 Sa-Token 的 loginType；不同域的令牌、会话互不相通；</li>
 *     <li>{@code paths}：属于该域的路径。条目为精确路径，或以 {@code /**} 结尾的目录前缀；</li>
 *     <li>{@code ignores}：该域内免登录的路径，支持 Ant 风格。</li>
 * </ul>
 * 声明由各模块在自己的 jar 中提供（框架默认后台域不声明，未命中任何声明时仍按后台校验）；
 * 服务与单体从类路径读取，网关在构建时把同一份声明打进自己的 jar，两边行为一致。
 *
 * @author tuoyu
 */
@Data
public class AuthDomainDeclaration {

    /**
     * 域标识（loginType）
     */
    private String type;

    /**
     * 属于该域的路径：精确路径或以 {@code /**} 结尾的目录前缀
     */
    private List<String> paths = new ArrayList<>();

    /**
     * 该域内免登录的路径（Ant 风格）
     */
    private List<String> ignores = new ArrayList<>();

}
