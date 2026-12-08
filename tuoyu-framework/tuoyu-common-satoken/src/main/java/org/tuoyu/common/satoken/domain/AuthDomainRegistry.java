package org.tuoyu.common.satoken.domain;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.util.AntPathMatcher;
import org.tuoyu.common.satoken.auth.RequestAuthenticator;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.concurrent.ConcurrentHashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 全部登录域的声明：从类路径 {@code classpath*:META-INF/tuoyu/auth-domains/*.yml} 加载，
 * 校验合法性与域间冲突，按"最长前缀"把请求路径解析到唯一一个域。
 * <p>
 * 未命中任何声明时返回 null，调用方按后台默认域处理（后台的登录校验行为不因本机制改变）。
 * 框架后台路径不写声明；默认域的 loginType 也不允许声明，避免与兜底逻辑打架。
 * <p>
 * 摘要按域计算（{@link #digestOf}），网关转发时带上它打包的每个域的摘要，服务端只比对请求所属的域，
 * 用于发现网关与服务部署的声明版本不一致（例如只升级了其中一侧）。
 *
 * @author tuoyu
 */
public class AuthDomainRegistry {

    /**
     * 声明的位置：每个域一个文件，文件名为域标识
     */
    public static final String LOCATION = "classpath*:META-INF/tuoyu/auth-domains/*.yml";

    private static final String PATH_SUFFIX = "/**";

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    private final List<AuthDomainDeclaration> declarations;

    private final Map<String, String> digestSource;

    private final Map<String, String> digests = new ConcurrentHashMap<>();

    /**
     * 从类路径加载全部声明。文件名与 type 不一致、paths 为空、条目不规范或跨域前缀冲突时拒绝启动
     *
     * @param resolver 资源解析器
     * @param defaultType 默认域（后台）的 loginType；声明中不允许出现
     * @throws IOException 读取声明失败
     */
    public AuthDomainRegistry(ResourcePatternResolver resolver, String defaultType) throws IOException {
        Resource[] resources = resolver.getResources(LOCATION);
        List<AuthDomainDeclaration> loaded = new ArrayList<>();
        Map<String, String> source = new LinkedHashMap<>();
        for (Resource resource : resources) {
            AuthDomainDeclaration declaration = parse(resource);
            validate(declaration, resource, defaultType);
            loaded.add(declaration);
            source.put(declaration.getType(), readContent(resource));
        }
        loaded.sort(Comparator.comparing(AuthDomainDeclaration::getType));
        this.declarations = List.copyOf(loaded);
        this.digestSource = Map.copyOf(source);
        checkConflicts();
    }

    /**
     * 无任何声明时的空注册表（纯框架部署；测试也可以直接构造）
     */
    public AuthDomainRegistry() {
        this.declarations = List.of();
        this.digestSource = Map.of();
    }

    private AuthDomainDeclaration parse(Resource resource) throws IOException {
        String name = resource.getFilename();
        AuthDomainDeclaration declaration;
        try (InputStream in = resource.getInputStream()) {
            declaration = new Yaml().loadAs(in, AuthDomainDeclaration.class);
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("登录域声明 " + name + " 无法解析：" + e.getMessage(), e);
        }
        if (declaration == null || declaration.getType() == null || name == null
            || !name.equals(declaration.getType() + ".yml")) {
            throw new IllegalStateException("登录域声明 " + name + " 中的 type 应与文件名一致");
        }
        return declaration;
    }

    private void validate(AuthDomainDeclaration declaration, Resource resource, String defaultType) {
        String where = "登录域声明 " + resource.getFilename();
        if (declaration.getType().equals(defaultType)) {
            throw new IllegalStateException(where + "：type " + defaultType + " 是后台默认域，不允许声明"
                + "（后台路径不需要声明，未命中任何声明时按后台校验）");
        }
        if (declaration.getPaths() == null || declaration.getPaths().isEmpty()) {
            throw new IllegalStateException(where + "：paths 不能为空");
        }
        for (String path : declaration.getPaths()) {
            if (!RequestAuthenticator.isCanonicalPath(stripSuffix(path))) {
                throw new IllegalStateException(where + "：paths 中的 " + path + " 不是规范的路径前缀"
                    + "（应为精确路径或以 " + PATH_SUFFIX + " 结尾）");
            }
        }
        if (declaration.getIgnores() != null) {
            for (String ignore : declaration.getIgnores()) {
                if (!RequestAuthenticator.isCanonicalPath(stripSuffix(ignore))) {
                    throw new IllegalStateException(where + "：ignores 中的 " + ignore + " 不是规范的路径");
                }
            }
        }
    }

    /**
     * 跨域前缀冲突：两个域把同一段路径划给自己（规范化后的前缀相同），无法确定归属，拒绝启动。
     * 前缀有长短之分时不冲突，运行时按更长的前缀解析
     */
    private void checkConflicts() {
        Map<String, String> owners = new LinkedHashMap<>();
        for (AuthDomainDeclaration declaration : declarations) {
            for (String path : declaration.getPaths()) {
                String prefix = stripSuffix(path);
                String previous = owners.putIfAbsent(prefix, declaration.getType());
                if (previous != null && !previous.equals(declaration.getType())) {
                    throw new IllegalStateException("登录域声明冲突：前缀 " + prefix
                        + " 同时属于 " + previous + " 与 " + declaration.getType()
                        + "，无法确定路径归属，请调整声明");
                }
            }
        }
    }

    /**
     * 把请求路径解析到唯一一个域：收集匹配的条目，规范化前缀最长者获胜（同长时不同域已被启动检查排除）
     *
     * @param path 完整路径
     * @return 命中的声明；未命中任何域时为 null（调用方按后台默认域处理）
     */
    public AuthDomainDeclaration resolve(String path) {
        if (declarations.isEmpty() || !RequestAuthenticator.isCanonicalPath(path)) {
            return null;
        }
        AuthDomainDeclaration matched = null;
        int matchedLength = -1;
        for (AuthDomainDeclaration declaration : declarations) {
            for (String pattern : declaration.getPaths()) {
                if (PATH_MATCHER.match(pattern, path) && stripSuffix(pattern).length() > matchedLength) {
                    matched = declaration;
                    matchedLength = stripSuffix(pattern).length();
                }
            }
        }
        return matched;
    }

    /**
     * @return 该域内免登录的路径是否包含请求路径
     */
    public boolean isIgnored(AuthDomainDeclaration declaration, String path) {
        if (declaration.getIgnores() == null) {
            return false;
        }
        return declaration.getIgnores().stream().anyMatch(pattern -> PATH_MATCHER.match(pattern, path));
    }

    /**
     * @return 按域标识取声明
     */
    public AuthDomainDeclaration byType(String type) {
        return declarations.stream()
            .filter(declaration -> declaration.getType().equals(type))
            .findFirst().orElse(null);
    }

    /**
     * 单个登录域声明内容的 SHA-256（{@code 域标识 \n 声明原文}）。
     * 网关转发时带上它打包的每个域的摘要，服务端只比对请求所属的域：网关打包的声明是启用的全部业务模块，
     * 各服务只持有自己负责的域，全集必然不同，不能比对全集
     */
    public String digestOf(String type) {
        String content = digestSource.get(type);
        if (content == null) {
            return "";
        }
        String current = digests.get(type);
        if (current == null) {
            current = HexFormat.of().formatHex(sha256().digest((type + "\n" + content).getBytes(StandardCharsets.UTF_8)));
            digests.put(type, current);
        }
        return current;
    }

    /**
     * @return 各域的摘要（域标识 → 摘要），网关打包声明后按域写入请求头
     */
    public Map<String, String> digests() {
        Map<String, String> all = new LinkedHashMap<>();
        for (String type : digestSource.keySet()) {
            all.put(type, digestOf(type));
        }
        return Map.copyOf(all);
    }

    private MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String readContent(Resource resource) throws IOException {
        try (InputStream in = resource.getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        }
    }

    private static String stripSuffix(String path) {
        return path.endsWith(PATH_SUFFIX) ? path.substring(0, path.length() - PATH_SUFFIX.length()) : path;
    }

}
