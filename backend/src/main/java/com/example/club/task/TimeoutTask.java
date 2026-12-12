package com.example.club.task;

import com.example.club.service.TimeoutService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 超时扫描定时任务。
 *
 * 扫描间隔、首次延迟、两个阈值都可以用配置/环境变量覆盖：
 *   TIMEOUT_ENABLED             是否启用（默认 true）
 *   TIMEOUT_REMIND_MINUTES      催办阈值（默认 2880 = 48 小时）
 *   TIMEOUT_ESCALATE_MINUTES    升级阈值（默认 4320 = 72 小时）
 *   TIMEOUT_SCAN_INTERVAL_MS    扫描间隔毫秒（默认 60000）
 *   TIMEOUT_INITIAL_DELAY_MS    首次延迟毫秒（默认 15000）
 */
@Component
public class TimeoutTask {

    private static final Logger log = LoggerFactory.getLogger(TimeoutTask.class);

    private final TimeoutService timeoutService;
    private final boolean enabled;

    public TimeoutTask(TimeoutService timeoutService,
                       @Value("${app.timeout.enabled:true}") boolean enabled) {
        this.timeoutService = timeoutService;
        this.enabled = enabled;
    }

    @Scheduled(
            fixedDelayString = "${app.timeout.scan-interval-ms:60000}",
            initialDelayString = "${app.timeout.initial-delay-ms:15000}")
    public void scan() {
        if (!enabled) {
            return;
        }
        try {
            timeoutService.scan();
        } catch (Exception e) {
            // 定时任务不能因为一次异常就停掉，记录日志后等下一轮
            log.error("超时扫描失败", e);
        }
    }
}
