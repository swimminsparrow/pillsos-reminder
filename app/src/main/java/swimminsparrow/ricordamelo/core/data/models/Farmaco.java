package swimminsparrow.ricordamelo.core.data.models;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Locale;

import swimminsparrow.ricordamelo.config.Constants;

public class Farmaco {

    public static final int SCHEDULE_TYPE_WEEKLY   = 0;
    public static final int SCHEDULE_TYPE_INTERVAL = 1;
    public static final int SCHEDULE_TYPE_CYCLE    = 2;

    private int id;
    private String nome;
    private List<ReminderTime> times = new ArrayList<>();
    private String imagePath;
    private List<Integer> days;
    private long whenToFinish;
    private int forever;

    private int scheduleType = SCHEDULE_TYPE_WEEKLY;
    private int intervalDays = 1;
    private int cycleOn = 1;
    private int cycleOff = 0;
    private long startDate = 0;

    public Farmaco() {
    }

    public Farmaco(Builder builder) {
        this.id = builder.id;
        this.nome = builder.nome;
        this.times = builder.times != null ? new ArrayList<>(builder.times) : new ArrayList<>();
        this.imagePath = builder.imagePath;
        this.days = builder.days;
        this.whenToFinish = builder.whenToFinish;
        this.forever = builder.forever;
        this.scheduleType = builder.scheduleType;
        this.intervalDays = builder.intervalDays;
        this.cycleOn = builder.cycleOn;
        this.cycleOff = builder.cycleOff;
        this.startDate = builder.startDate;
    }

    public static class Builder {
        private int id = 0;
        private String nome;
        private List<ReminderTime> times = new ArrayList<>();
        private String imagePath = "";
        private List<Integer> days = java.util.Arrays.asList(1, 1, 1, 1, 1, 1, 1);
        private long whenToFinish = 0L;
        private int forever = 1;
        private int scheduleType = SCHEDULE_TYPE_WEEKLY;
        private int intervalDays = 1;
        private int cycleOn = 1;
        private int cycleOff = 0;
        private long startDate = 0L;

        public Builder() {}

        public Builder(Farmaco copy) {
            if (copy != null) {
                this.id = copy.getId();
                this.nome = copy.getNome();
                this.times = copy.getTimes() != null ? new ArrayList<>(copy.getTimes()) : new ArrayList<>();
                this.imagePath = copy.getImagePath();
                this.days = copy.getDays() != null ? new ArrayList<>(copy.getDays()) : java.util.Arrays.asList(1, 1, 1, 1, 1, 1, 1);
                this.whenToFinish = copy.getWhenToFinish();
                this.forever = copy.getForever();
                this.scheduleType = copy.getScheduleType();
                this.intervalDays = copy.getIntervalDays();
                this.cycleOn = copy.getCycleOn();
                this.cycleOff = copy.getCycleOff();
                this.startDate = copy.getStartDate();
            }
        }

        public Builder id(int id) { this.id = id; return this; }
        public Builder nome(String nome) { this.nome = nome; return this; }
        public Builder times(List<ReminderTime> times) { this.times = times != null ? times : new ArrayList<>(); return this; }
        public Builder addTime(ReminderTime time) { if (time != null) this.times.add(time); return this; }
        public Builder addTime(int hour, int minute) { this.times.add(new ReminderTime(hour, minute)); return this; }
        public Builder imagePath(String imagePath) { this.imagePath = imagePath; return this; }
        public Builder days(List<Integer> days) { this.days = days; return this; }
        public Builder whenToFinish(long whenToFinish) { this.whenToFinish = whenToFinish; return this; }
        public Builder forever(int forever) { this.forever = forever; return this; }
        public Builder scheduleType(int scheduleType) { this.scheduleType = scheduleType; return this; }
        public Builder intervalDays(int intervalDays) { this.intervalDays = intervalDays; return this; }
        public Builder cycleOn(int cycleOn) { this.cycleOn = cycleOn; return this; }
        public Builder cycleOff(int cycleOff) { this.cycleOff = cycleOff; return this; }
        public Builder startDate(long startDate) { this.startDate = startDate; return this; }

        public Farmaco build() {
            return new Farmaco(this);
        }
    }

    public static class FarmacoTable {
        public static final String TABLE_NAME    = "AvvertimiTable";
        public static final String ID            = "ID";
        public static final String NOME          = "Nome";
        public static final String TIMES         = "Times";
        public static final String ORE           = "Ore";
        public static final String MINUTI        = "Minuti";
        public static final String DAYS          = "Days";
        public static final String IMAGEPATH     = "ImagePath";
        public static final String WHENTOFINISH  = "WhenToFinish";
        public static final String FOREVER       = "Forever";
        public static final String SCHEDULE_TYPE = "ScheduleType";
        public static final String INTERVAL_DAYS = "IntervalDays";
        public static final String CYCLE_ON      = "CycleOn";
        public static final String CYCLE_OFF     = "CycleOff";
        public static final String START_DATE    = "StartDate";

        public static final String SQL_CREATE =
                "CREATE TABLE " + TABLE_NAME + " (" +
                        ID + " INTEGER PRIMARY KEY AUTOINCREMENT," +
                        NOME + " TEXT," +
                        TIMES + " TEXT," +
                        ORE + " TEXT," +
                        MINUTI + " TEXT," +
                        DAYS + " TEXT," +
                        IMAGEPATH + " TEXT," +
                        WHENTOFINISH + " INTEGER," +
                        FOREVER + " INTEGER," +
                        SCHEDULE_TYPE + " INTEGER DEFAULT 0," +
                        INTERVAL_DAYS + " INTEGER DEFAULT 1," +
                        CYCLE_ON + " INTEGER DEFAULT 0," +
                        CYCLE_OFF + " INTEGER DEFAULT 0," +
                        START_DATE + " INTEGER DEFAULT 0)";
    }

    /**
     * Sorts reminder times ascending.
     */
    public void ordinaOrari() {
        if (this.times != null) {
            java.util.Collections.sort(this.times);
        }
    }

    /**
     * Calculates the difference in calendar days between two epoch timestamps,
     * normalized to noon (12:00) to protect against daylight saving time transitions.
     */
    public static long getCalendarDayDiff(long startMillis, long currentMillis) {
        Calendar c1 = Calendar.getInstance();
        c1.setTimeInMillis(startMillis);
        c1.set(Calendar.HOUR_OF_DAY, 12);
        c1.set(Calendar.MINUTE, 0);
        c1.set(Calendar.SECOND, 0);
        c1.set(Calendar.MILLISECOND, 0);

        Calendar c2 = Calendar.getInstance();
        c2.setTimeInMillis(currentMillis);
        c2.set(Calendar.HOUR_OF_DAY, 12);
        c2.set(Calendar.MINUTE, 0);
        c2.set(Calendar.SECOND, 0);
        c2.set(Calendar.MILLISECOND, 0);

        long diffMillis = c2.getTimeInMillis() - c1.getTimeInMillis();
        return Math.round((double) diffMillis / (24.0 * 60.0 * 60.0 * 1000.0));
    }

    /**
     * Evaluates if a given date is active according to the schedule pattern.
     */
    public boolean isDateActive(Calendar cal) {
        if (scheduleType == SCHEDULE_TYPE_INTERVAL) {
            if (startDate <= 0) return true;
            long diff = getCalendarDayDiff(startDate, cal.getTimeInMillis());
            if (diff < 0) return false;
            int interval = Math.max(1, intervalDays);
            return (diff % interval) == 0;
        } else if (scheduleType == SCHEDULE_TYPE_CYCLE) {
            if (startDate <= 0) return true;
            long diff = getCalendarDayDiff(startDate, cal.getTimeInMillis());
            if (diff < 0) return false;
            int on = Math.max(1, cycleOn);
            int off = Math.max(0, cycleOff);
            int cycle = on + off;
            if (cycle <= 0) return true;
            long dayInCycle = diff % cycle;
            return dayInCycle < on;
        } else {
            // SCHEDULE_TYPE_WEEKLY
            if (startDate > 0 && getCalendarDayDiff(startDate, cal.getTimeInMillis()) < 0) {
                return false;
            }
            int dayIndex = cal.get(Calendar.DAY_OF_WEEK) - 1; // 0=Sun ... 6=Sat
            if (days == null || dayIndex < 0 || dayIndex >= days.size()) return false;
            return days.get(dayIndex) == 1;
        }
    }

    /** Returns {@code true} if the therapy has a configured start date strictly after today. */
    public boolean isBeforeStartDate() {
        return startDate > 0 && getCalendarDayDiff(System.currentTimeMillis(), startDate) > 0;
    }

    /**
     * Returns the epoch-millisecond timestamp of the next scheduled alarm,
     * or 0 if none is found.
     */
    public long getNextAlarm() {
        long nextAlarm = 0;
        GregorianCalendar now       = (GregorianCalendar) GregorianCalendar.getInstance();
        GregorianCalendar finishCal = new GregorianCalendar();
        finishCal.setTimeInMillis(getWhenToFinish());
        finishCal.set(Calendar.HOUR_OF_DAY, 23);
        finishCal.set(Calendar.MINUTE, 59);
        finishCal.set(Calendar.SECOND, 59);
        finishCal.set(Calendar.MILLISECOND, 999);

        boolean active = now.compareTo(finishCal) <= 0 || isForever();
        if (!active) return 0;

        // Jump directly to startDate when it is in the future so therapies starting
        // more than a year ahead are still resolved in O(1).
        GregorianCalendar searchStart = (GregorianCalendar) now.clone();
        if (startDate > 0 && getCalendarDayDiff(now.getTimeInMillis(), startDate) > 0) {
            searchStart.setTimeInMillis(startDate);
            searchStart.set(Calendar.HOUR_OF_DAY, 0);
            searchStart.set(Calendar.MINUTE, 0);
            searchStart.set(Calendar.SECOND, 0);
            searchStart.set(Calendar.MILLISECOND, 0);
        }

        int timeCount = getTimesCount();
        int maxLookaheadDays = Math.max(365, Math.max(intervalDays, cycleOn + cycleOff) + 7);

        for (int dayOffset = 0; dayOffset <= maxLookaheadDays; dayOffset++) {
            GregorianCalendar dayCandidate = (GregorianCalendar) searchStart.clone();
            dayCandidate.add(Calendar.DAY_OF_YEAR, dayOffset);

            // Skip if beyond finish date (and not forever)
            if (!isForever() && dayCandidate.after(finishCal)) break;

            if (!isDateActive(dayCandidate)) continue;

            boolean foundOnThisDay = false;
            for (int j = 0; j < timeCount; j++) {
                ReminderTime rt = times.get(j);

                GregorianCalendar candidate = (GregorianCalendar) dayCandidate.clone();
                candidate.set(Calendar.HOUR_OF_DAY, rt.getHour());
                candidate.set(Calendar.MINUTE, rt.getMinute());
                candidate.set(Calendar.SECOND, 0);
                candidate.set(Calendar.MILLISECOND, 0);

                // Skip if already in the past or currently firing (within grace period)
                if (candidate.getTimeInMillis() <= now.getTimeInMillis() + Constants.ALARM_TRIGGER_GRACE_PERIOD_MS) continue;

                // Skip if beyond finish date (and not forever)
                if (!isForever() && candidate.compareTo(finishCal) > 0) continue;

                long ms = candidate.getTimeInMillis();
                if (nextAlarm == 0 || ms < nextAlarm) {
                    nextAlarm = ms;
                    foundOnThisDay = true;
                }
            }

            if (foundOnThisDay) {
                break;
            }
        }
        return nextAlarm;
    }

    /** Formats the next alarm time as {@code "HH:mm"}, or {@code "--:--"} if none. */
    public String getNextTimeFormatted() {
        long millis = getNextAlarm();
        if (millis == 0) return "--:--";
        Date date = new Date(millis);
        return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(date);
    }

    public int getId() {
        return id;
    }

    public Farmaco setId(int id) {
        this.id = id;
        return this;
    }

    public String getNome() {
        return nome;
    }

    public Farmaco setNome(String nome) {
        this.nome = nome;
        return this;
    }

    public List<ReminderTime> getTimes() {
        return times;
    }

    public Farmaco setTimes(List<ReminderTime> times) {
        this.times = times != null ? times : new ArrayList<>();
        return this;
    }

    public Farmaco addTime(ReminderTime time) {
        if (time != null) {
            this.times.add(time);
        }
        return this;
    }

    public Farmaco addTime(int hour, int minute) {
        this.times.add(new ReminderTime(hour, minute));
        return this;
    }

    public int getTimesCount() {
        return times != null ? times.size() : 0;
    }

    public ReminderTime getTime(int i) {
        return times.get(i);
    }

    public String getImagePath() {
        return imagePath;
    }

    public Farmaco setImagePath(String imagePath) {
        this.imagePath = imagePath;
        return this;
    }

    public List<Integer> getDays() {
        return days;
    }

    public Farmaco setDays(List<Integer> days) {
        this.days = days;
        return this;
    }

    public long getWhenToFinish() {
        return whenToFinish;
    }

    public Farmaco setWhenToFinish(long whenToFinish) {
        this.whenToFinish = whenToFinish;
        return this;
    }

    public int getForever() {
        return forever;
    }

    public Farmaco setForever(int forever) {
        this.forever = forever;
        return this;
    }

    public boolean isForever() {
        return forever == 1;
    }

    public int getDay(int day) {
        return days.get(day);
    }

    public boolean isEveryDayAlarm() {
        return (scheduleType == SCHEDULE_TYPE_WEEKLY && days != null && !days.contains(0))
                || (scheduleType == SCHEDULE_TYPE_INTERVAL && intervalDays <= 1);
    }

    public int getScheduleType() {
        return scheduleType;
    }

    public Farmaco setScheduleType(int scheduleType) {
        this.scheduleType = scheduleType;
        return this;
    }

    public int getIntervalDays() {
        return intervalDays;
    }

    public Farmaco setIntervalDays(int intervalDays) {
        this.intervalDays = intervalDays;
        return this;
    }

    public int getCycleOn() {
        return cycleOn;
    }

    public Farmaco setCycleOn(int cycleOn) {
        this.cycleOn = cycleOn;
        return this;
    }

    public int getCycleOff() {
        return cycleOff;
    }

    public Farmaco setCycleOff(int cycleOff) {
        this.cycleOff = cycleOff;
        return this;
    }

    public long getStartDate() {
        return startDate;
    }

    public Farmaco setStartDate(long startDate) {
        this.startDate = startDate;
        return this;
    }
}
