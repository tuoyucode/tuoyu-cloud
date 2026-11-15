package org.tuoyu.workflow;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.metrics.buffering.BufferingApplicationStartup;

/**
 * 工作流模块
 *
 * @author tuoyu
 */
@Slf4j
@SpringBootApplication
public class TuoYuWorkflowApplication {

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(TuoYuWorkflowApplication.class);
        application.setApplicationStartup(new BufferingApplicationStartup(2048));
        application.run(args);
        log.info("工作流模块启动成功");
    }

}
