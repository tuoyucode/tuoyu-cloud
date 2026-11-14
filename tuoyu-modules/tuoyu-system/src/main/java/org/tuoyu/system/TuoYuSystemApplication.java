package org.tuoyu.system;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.metrics.buffering.BufferingApplicationStartup;

/**
 * 系统模块
 *
 * @author tuoyu
 */
@Slf4j
@SpringBootApplication
public class TuoYuSystemApplication {

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(TuoYuSystemApplication.class);
        application.setApplicationStartup(new BufferingApplicationStartup(2048));
        application.run(args);
        log.info("系统模块启动成功");
    }

}
