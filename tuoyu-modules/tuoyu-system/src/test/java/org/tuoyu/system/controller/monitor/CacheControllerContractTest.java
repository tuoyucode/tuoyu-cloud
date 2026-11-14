package org.tuoyu.system.controller.monitor;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.redisson.spring.data.connection.RedissonConnectionFactory;
import org.springframework.data.redis.connection.RedisCommands;
import org.springframework.data.redis.connection.RedisConnection;
import org.tuoyu.common.core.domain.ApiResult;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 缓存监控只返回不敏感的 Redis 信息
 */
@DisplayName("缓存监控契约")
class CacheControllerContractTest {

    private static Properties props(String... pairs) {
        Properties p = new Properties();
        for (int i = 0; i < pairs.length; i += 2) {
            p.setProperty(pairs[i], pairs[i + 1]);
        }
        return p;
    }

    private static Properties section(String name) {
        return switch (name) {
            case "server" -> props("redis_version", "7.2.4", "redis_mode", "standalone", "tcp_port", "6379",
                "uptime_in_seconds", "3600", "executable", "/usr/local/bin/redis-server", "config_file", "/etc/redis.conf",
                "os", "Linux", "process_id", "1", "run_id", "abc");
            case "persistence" -> props("aof_enabled", "0", "rdb_last_bgsave_status", "ok", "rdb_changes_since_last_save", "5");
            case "memory" -> props("used_memory_human", "1.2M", "maxmemory_policy", "noeviction");
            case "clients" -> props("connected_clients", "3");
            case "stats" -> props("total_commands_processed", "100", "keyspace_hits", "7");
            case "keyspace" -> props("db0", "keys=5,expires=1,avg_ttl=0");
            case "replication" -> props("role", "master", "master_replid", "secret-id");
            case "cpu" -> props("used_cpu_sys", "1.0");
            case "commandstats" -> props("cmdstat_get", "calls=10,usec=20,usec_per_call=2.00", "cmdstat_set", "calls=4,usec=8,usec_per_call=2.00");
            default -> new Properties();
        };
    }

    private static Properties all() {
        Properties p = new Properties();
        for (String s : List.of("server", "persistence", "memory", "clients", "stats", "keyspace", "replication", "cpu")) {
            p.putAll(section(s));
        }
        return p;
    }

    @Test
    @DisplayName("统计信息：库中键数与每个命令的调用次数")
    void stats() throws Exception {
        CacheController.CacheListInfoVo info = call();
        assertEquals(5L, info.dbSize());
        assertThat(info.commandStats()).containsExactlyInAnyOrder(Map.of("name", "get", "value", "10"), Map.of("name", "set", "value", "4"));
    }

    @Test
    @DisplayName("INFO 只含 server 中的版本、模式、端口、运行时长，persistence 中的两个状态，以及 memory、clients、stats、keyspace")
    void infoTrimmed() throws Exception {
        Properties info = call().info();
        Set<String> expected = new HashSet<>(Set.of("redis_version", "redis_mode", "tcp_port", "uptime_in_seconds",
            "aof_enabled", "rdb_last_bgsave_status", "used_memory_human", "maxmemory_policy", "connected_clients",
            "total_commands_processed", "keyspace_hits", "db0"));
        assertEquals(expected, info.stringPropertyNames());
        assertEquals("7.2.4", info.getProperty("redis_version"));
        assertEquals("ok", info.getProperty("rdb_last_bgsave_status"));
    }

    private RedisConnection connection;

    private CacheController.CacheListInfoVo call() throws Exception {
        RedisCommands commands = mock(RedisCommands.class);
        connection = mock(RedisConnection.class);
        when(commands.info(anyString())).thenAnswer(inv -> section(inv.getArgument(0)));
        when(commands.info()).thenAnswer(inv -> all());
        when(commands.dbSize()).thenReturn(5L);
        when(connection.commands()).thenReturn(commands);
        when(connection.serverCommands()).thenReturn(commands);
        when(connection.info(anyString())).thenAnswer(inv -> section(inv.getArgument(0)));
        when(connection.info()).thenAnswer(inv -> all());
        when(connection.dbSize()).thenReturn(5L);
        RedissonConnectionFactory factory = mock(RedissonConnectionFactory.class);
        when(factory.getConnection()).thenReturn(connection);
        ApiResult<CacheController.CacheListInfoVo> result = new CacheController(factory).getInfo();
        verify(connection, atLeastOnce()).close();
        return result.getData();
    }
}
