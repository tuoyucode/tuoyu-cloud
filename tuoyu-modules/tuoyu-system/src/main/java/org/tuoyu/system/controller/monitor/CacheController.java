package org.tuoyu.system.controller.monitor;

import cn.dev33.satoken.annotation.SaCheckPermission;
import org.redisson.spring.data.connection.RedissonConnectionFactory;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisServerCommands;
import org.springframework.data.redis.core.RedisConnectionUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.tuoyu.common.core.domain.ApiResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * 缓存监控（只读）。
 * <p>
 * Redis 由所有租户共用，{@code INFO} 中还有可执行文件与配置文件路径、复制 ID、主机信息等内容，
 * 不整段返回，只挑监控页需要且不含部署信息的项。
 *
 * @author tuoyu
 */
@RestController
@RequestMapping("/cache")
public class CacheController {

    private static final String COMMAND_PREFIX = "cmdstat_";

    private static final String CALLS_PREFIX = "calls=";

    /**
     * server 段中允许返回的项（版本、模式、端口、运行时长）
     */
    private static final List<String> SERVER_KEYS = List.of("redis_version", "redis_mode", "tcp_port", "uptime_in_seconds");

    /**
     * persistence 段中允许返回的项（AOF 开关、最近一次 RDB 快照结果）
     */
    private static final List<String> PERSISTENCE_KEYS = List.of("aof_enabled", "rdb_last_bgsave_status");

    /**
     * 整段返回的项：内存、客户端、统计、键空间，没有部署信息
     */
    private static final List<String> FULL_SECTIONS = List.of("memory", "clients", "stats", "keyspace");

    private final RedissonConnectionFactory connectionFactory;

    public CacheController(RedissonConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    /**
     * 缓存信息：服务器概况、库中键数、各命令的调用次数
     */
    @SaCheckPermission("monitor:cache:list")
    @GetMapping
    public ApiResult<CacheListInfoVo> getInfo() throws Exception {
        RedisConnection connection = connectionFactory.getConnection();
        try {
            RedisServerCommands commands = connection.serverCommands();
            return ApiResult.ok(new CacheListInfoVo(readInfo(commands), commands.dbSize(), readCommandStats(commands)));
        } finally {
            RedisConnectionUtils.releaseConnection(connection, connectionFactory);
        }
    }

    /**
     * 按段读取并裁剪 {@code INFO}；同名键以先出现的为准
     */
    private Properties readInfo(RedisServerCommands commands) {
        Properties info = new Properties();
        copyKeys(commands.info("server"), SERVER_KEYS, info);
        copyKeys(commands.info("persistence"), PERSISTENCE_KEYS, info);
        for (String section : FULL_SECTIONS) {
            Properties part = commands.info(section);
            if (part == null) {
                continue;
            }
            for (String key : part.stringPropertyNames()) {
                info.putIfAbsent(key, part.getProperty(key));
            }
        }
        return info;
    }

    /**
     * 复制段中列出的键；段或键不存在时跳过
     */
    private static void copyKeys(Properties section, List<String> keys, Properties target) {
        if (section == null) {
            return;
        }
        for (String key : keys) {
            String value = section.getProperty(key);
            if (value != null) {
                target.putIfAbsent(key, value);
            }
        }
    }

    /**
     * 命令统计：{@code cmdstat_get = calls=10,usec=20,…} 转为 {@code {name: get, value: "10"}}
     */
    private List<Map<String, String>> readCommandStats(RedisServerCommands commands) {
        Properties stats = commands.info("commandstats");
        List<Map<String, String>> result = new ArrayList<>();
        if (stats == null) {
            return result;
        }
        for (String key : stats.stringPropertyNames()) {
            if (!key.startsWith(COMMAND_PREFIX)) {
                continue;
            }
            String value = stats.getProperty(key);
            int calls = value.indexOf(CALLS_PREFIX);
            int end = value.indexOf(",usec", calls);
            if (calls < 0 || end < 0) {
                continue;
            }
            result.add(Map.of("name", key.substring(COMMAND_PREFIX.length()),
                "value", value.substring(calls + CALLS_PREFIX.length(), end)));
        }
        return result;
    }

    /**
     * 缓存监控信息
     *
     * @param info         服务器概况（裁剪后的 INFO）
     * @param dbSize       库中键数
     * @param commandStats 各命令的调用次数
     */
    public record CacheListInfoVo(Properties info, Long dbSize, List<Map<String, String>> commandStats) {
    }

}
