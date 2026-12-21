package com.projectii.Nei.payload.utitityRecords;


import com.projectii.Nei.model.Task;

import java.util.UUID;

public record AlarmNotification(UUID taskId, String title, Kind kind, long minutesLeft) {
    public enum Kind { START, REMINDER, TIMES_UP }

    public static AlarmNotification start(Task t, long left)    { return new AlarmNotification(t.getId(), t.getTitle(), Kind.START, left); }
    public static AlarmNotification reminder(Task t, long left) { return new AlarmNotification(t.getId(), t.getTitle(), Kind.REMINDER, left); }
    public static AlarmNotification timesUp(Task t)             { return new AlarmNotification(t.getId(), t.getTitle(), Kind.TIMES_UP, 0); }

    /** Used for the log line and anything that wants one string. */
    public String message() {
        return switch (kind) {
            case START    -> "Time to start: " + title;
            case REMINDER -> title + " is still pending (" + left(minutesLeft) + ")";
            case TIMES_UP -> "Time's up: " + title;
        };
    }

    /** Toast heading, so the type is clear at a glance. */
    public String heading() {
        return switch (kind) {
            case START    -> "Time to start";
            case REMINDER -> "Reminder";
            case TIMES_UP -> "Time's up";
        };
    }

    /** Toast body: the task name, plus the time left for reminders. */
    public String body() {
        return switch (kind) {
            case START, TIMES_UP -> title;
            case REMINDER        -> title + " · " + left(minutesLeft);
        };
    }

    private static String left(long minutes) {
        long h = minutes / 60, m = minutes % 60;
        if (h == 0) return m + "m left";
        return m == 0 ? h + "h left" : h + "h " + m + "m left";
    }
}