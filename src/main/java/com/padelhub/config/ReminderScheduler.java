package com.padelhub.config;

import com.padelhub.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

/**
 * Turns on Spring's scheduler and runs the reminder job every 10 minutes.
 * The first run is 10 minutes after start-up: the demo data is loaded by then, and the tests (which take
 * less than a minute) never see the job running in the background.
 */
@Configuration
@EnableScheduling
public class ReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReminderScheduler.class);

    private final NotificationService notificationService;

    public ReminderScheduler(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Scheduled(initialDelay = 10, fixedRate = 10, timeUnit = TimeUnit.MINUTES)
    public void sendReminders() {
        int reminded = notificationService.sendReminders(LocalDateTime.now());
        log.info("Reminder job: {} player(s) reminded", reminded);
    }
}
