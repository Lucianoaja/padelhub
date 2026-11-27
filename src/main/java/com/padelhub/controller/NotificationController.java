package com.padelhub.controller;

import com.padelhub.dto.ReminderRunResponse;
import com.padelhub.model.AppUser;
import com.padelhub.service.AppUserService;
import com.padelhub.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The reminder job runs by itself every 10 minutes; this lets staff run it at once.
 * Users read their own notifications at /api/me/notifications.
 */
@RestController
@RequestMapping("/api/notifications")
@Tag(name = "Notifications", description = "Reminder job. Send X-Username.")
public class NotificationController {

    private final NotificationService notificationService;
    private final AppUserService userService;

    public NotificationController(NotificationService notificationService, AppUserService userService) {
        this.notificationService = notificationService;
        this.userService = userService;
    }

    @PostMapping("/reminders")
    @Operation(summary = "Run the reminder job now: remind every player of a reservation in the next 24 hours, "
            + "never twice (RECEPTIONIST, MANAGER)")
    public ReminderRunResponse runReminders(@RequestHeader("X-Username") String username) {
        AppUser currentUser = userService.getActiveUser(username);
        return new ReminderRunResponse(notificationService.runRemindersNow(currentUser));
    }
}
