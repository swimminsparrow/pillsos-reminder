package swimminsparrow.ricordamelo.core.data.models;

import androidx.annotation.NonNull;

import java.io.Serializable;
import java.util.Locale;

/**
 * Immutable value object representing a specific time of day (hour and minute) for a reminder.
 */
public final class ReminderTime implements Comparable<ReminderTime>, Serializable {

    private final int hour;    // 0-23
    private final int minute;  // 0-59

    public ReminderTime(int hour, int minute) {
        if (hour < 0 || hour > 23) {
            throw new IllegalArgumentException("Hour must be between 0 and 23, got: " + hour);
        }
        if (minute < 0 || minute > 59) {
            throw new IllegalArgumentException("Minute must be between 0 and 59, got: " + minute);
        }
        this.hour = hour;
        this.minute = minute;
    }

    public static ReminderTime of(int hour, int minute) {
        return new ReminderTime(hour, minute);
    }

    /**
     * Parses a string in "HH:mm" or "H:m" format.
     * Returns null if text is null or invalid.
     */
    public static ReminderTime parse(String text) {
        if (text == null) return null;
        String trimmed = text.trim();
        int colonIdx = trimmed.indexOf(':');
        if (colonIdx <= 0 || colonIdx >= trimmed.length() - 1) return null;
        try {
            int h = Integer.parseInt(trimmed.substring(0, colonIdx).trim());
            int m = Integer.parseInt(trimmed.substring(colonIdx + 1).trim());
            return new ReminderTime(h, m);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public int getHour() {
        return hour;
    }

    public int getMinute() {
        return minute;
    }

    public String getHourFormatted() {
        return hour < 10 ? "0" + hour : String.valueOf(hour);
    }

    public String getMinuteFormatted() {
        return minute < 10 ? "0" + minute : String.valueOf(minute);
    }

    public String getFormatted() {
        return String.format(Locale.US, "%02d:%02d", hour, minute);
    }

    public int toMinutesOfDay() {
        return hour * 60 + minute;
    }

    @Override
    public int compareTo(@NonNull ReminderTime other) {
        return Integer.compare(this.toMinutesOfDay(), other.toMinutesOfDay());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ReminderTime)) return false;
        ReminderTime that = (ReminderTime) o;
        return hour == that.hour && minute == that.minute;
    }

    @Override
    public int hashCode() {
        return 31 * hour + minute;
    }

    @NonNull
    @Override
    public String toString() {
        return getFormatted();
    }
}
