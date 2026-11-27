package com.padelhub.dto;

/**
 * Result of running the reminder job by hand: how many players got a reminder this time.
 */
public record ReminderRunResponse(int playersReminded) {
}
