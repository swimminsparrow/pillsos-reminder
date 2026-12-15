package swimminsparrow.ricordamelo.core.data.models;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class FarmacoTest {

    @Test
    public void testReminderTimeBasics() {
        ReminderTime rt = new ReminderTime(8, 30);
        assertEquals(8, rt.getHour());
        assertEquals(30, rt.getMinute());
        assertEquals("08:30", rt.getFormatted());
        assertEquals("08", rt.getHourFormatted());
        assertEquals("30", rt.getMinuteFormatted());
        assertEquals(510, rt.toMinutesOfDay());

        ReminderTime parsed = ReminderTime.parse("14:05");
        assertNotNull(parsed);
        assertEquals(14, parsed.getHour());
        assertEquals(5, parsed.getMinute());
        assertEquals("14:05", parsed.getFormatted());

        // Comparison / Sorting
        assertTrue(rt.compareTo(parsed) < 0);
        assertEquals(rt, new ReminderTime(8, 30));
        assertNotEquals(rt, parsed);

        // Invalid parsing
        assertNull(ReminderTime.parse(null));
        assertNull(ReminderTime.parse("invalid"));
        assertNull(ReminderTime.parse("25:00"));
    }

    @Test
    public void testFarmacoCreationAndProperties() {
        List<ReminderTime> times = new ArrayList<>(Arrays.asList(
                new ReminderTime(8, 30),
                new ReminderTime(20, 0)
        ));
        List<Integer> days = new ArrayList<>(Arrays.asList(1, 1, 1, 1, 1, 0, 0)); // Mon-Fri
        long finish = System.currentTimeMillis() + 86400000L;

        Farmaco farmaco = new Farmaco.Builder()
                .id(1)
                .nome("Aspirina")
                .times(times)
                .imagePath("/path/img")
                .days(days)
                .whenToFinish(finish)
                .forever(0)
                .build();

        assertEquals(1, farmaco.getId());
        assertEquals("Aspirina", farmaco.getNome());
        assertEquals("/path/img", farmaco.getImagePath());
        assertEquals(2, farmaco.getTimesCount());
        assertEquals("08:30", farmaco.getTime(0).getFormatted());
        assertEquals("20:00", farmaco.getTime(1).getFormatted());
        assertEquals(1, (int) farmaco.getDay(0));
        assertEquals(0, farmaco.getForever());
        assertFalse(farmaco.isForever());
    }

    @Test
    public void testForeverFlag() {
        Farmaco farmaco = new Farmaco.Builder()
                .nome("Tachipirina")
                .addTime(12, 0)
                .forever(1)
                .build();
        assertTrue(farmaco.isForever());
    }

    @Test
    public void testOrdinaOrari() {
        Farmaco farmaco = new Farmaco.Builder()
                .nome("Cardioaspirina")
                .addTime(20, 15)
                .addTime(8, 30)
                .addTime(14, 0)
                .addTime(8, 15)
                .build();

        farmaco.ordinaOrari();

        // Check that times are sorted ascending by both hour and minute
        assertEquals(4, farmaco.getTimesCount());
        assertEquals("08:15", farmaco.getTime(0).getFormatted());
        assertEquals("08:30", farmaco.getTime(1).getFormatted());
        assertEquals("14:00", farmaco.getTime(2).getFormatted());
        assertEquals("20:15", farmaco.getTime(3).getFormatted());
    }

    @Test
    public void testIntervalScheduleAlternateDays() {
        // User B: alternate days starting from Friday
        java.util.Calendar startCal = java.util.Calendar.getInstance();
        startCal.set(2026, java.util.Calendar.MAY, 1, 0, 0, 0); // Friday May 1, 2026

        List<Integer> days = new ArrayList<>(Arrays.asList(1, 1, 1, 1, 1, 1, 1));

        Farmaco farmaco = new Farmaco.Builder()
                .nome("Medicine B")
                .addTime(8, 0)
                .days(days)
                .forever(1)
                .scheduleType(Farmaco.SCHEDULE_TYPE_INTERVAL)
                .intervalDays(2)
                .startDate(startCal.getTimeInMillis())
                .build();

        assertEquals(Farmaco.SCHEDULE_TYPE_INTERVAL, farmaco.getScheduleType());
        assertEquals(2, farmaco.getIntervalDays());

        // May 1 (Day 0) -> Active
        java.util.Calendar testCal = java.util.Calendar.getInstance();
        testCal.set(2026, java.util.Calendar.MAY, 1, 10, 0, 0);
        assertTrue(farmaco.isDateActive(testCal));

        // May 2 (Day 1) -> Inactive (skip Saturday)
        testCal.set(2026, java.util.Calendar.MAY, 2, 10, 0, 0);
        assertFalse(farmaco.isDateActive(testCal));

        // May 3 (Day 2) -> Active (Sunday)
        testCal.set(2026, java.util.Calendar.MAY, 3, 10, 0, 0);
        assertTrue(farmaco.isDateActive(testCal));

        // May 4 (Day 3) -> Inactive (skip Monday)
        testCal.set(2026, java.util.Calendar.MAY, 4, 10, 0, 0);
        assertFalse(farmaco.isDateActive(testCal));

        // May 5 (Day 4) -> Active (Tuesday)
        testCal.set(2026, java.util.Calendar.MAY, 5, 10, 0, 0);
        assertTrue(farmaco.isDateActive(testCal));

        // May 8 (Day 7, next Friday) -> Inactive! (Flips alternate week)
        testCal.set(2026, java.util.Calendar.MAY, 8, 10, 0, 0);
        assertFalse(farmaco.isDateActive(testCal));

        // May 9 (Day 8, next Saturday) -> Active!
        testCal.set(2026, java.util.Calendar.MAY, 9, 10, 0, 0);
        assertTrue(farmaco.isDateActive(testCal));
    }

    @Test
    public void testCycleSchedule() {
        // User C: 10 days ON, 5 days OFF
        java.util.Calendar startCal = java.util.Calendar.getInstance();
        startCal.set(2026, java.util.Calendar.JUNE, 1, 0, 0, 0); // Day 0

        List<Integer> days = new ArrayList<>(Arrays.asList(1, 1, 1, 1, 1, 1, 1));

        Farmaco farmaco = new Farmaco.Builder()
                .nome("Medicine C")
                .addTime(9, 0)
                .days(days)
                .forever(1)
                .scheduleType(Farmaco.SCHEDULE_TYPE_CYCLE)
                .cycleOn(10)
                .cycleOff(5)
                .startDate(startCal.getTimeInMillis())
                .build();

        assertEquals(Farmaco.SCHEDULE_TYPE_CYCLE, farmaco.getScheduleType());
        assertEquals(10, farmaco.getCycleOn());
        assertEquals(5, farmaco.getCycleOff());

        java.util.Calendar testCal = java.util.Calendar.getInstance();

        // Days 0..9 (June 1..10) should all be active
        for (int d = 1; d <= 10; d++) {
            testCal.set(2026, java.util.Calendar.JUNE, d, 12, 0, 0);
            assertTrue("Day " + d + " should be active", farmaco.isDateActive(testCal));
        }

        // Days 10..14 (June 11..15) should be pause (inactive)
        for (int d = 11; d <= 15; d++) {
            testCal.set(2026, java.util.Calendar.JUNE, d, 12, 0, 0);
            assertFalse("Day " + d + " should be pause", farmaco.isDateActive(testCal));
        }

        // Day 15 (June 16) -> Cycle repeats, active!
        testCal.set(2026, java.util.Calendar.JUNE, 16, 12, 0, 0);
        assertTrue("Day 16 should be active again", farmaco.isDateActive(testCal));
    }

    @Test
    public void testBirthControl21_7Cycle() {
        // 21 days ON (daily), 7 days OFF (pause)
        java.util.Calendar startCal = java.util.Calendar.getInstance();
        startCal.set(2026, java.util.Calendar.JUNE, 1, 0, 0, 0); // Day 0: June 1

        List<Integer> days = new ArrayList<>(Arrays.asList(1, 1, 1, 1, 1, 1, 1));

        Farmaco farmaco = new Farmaco.Builder()
                .nome("Pillola 21/7")
                .addTime(21, 0)
                .days(days)
                .forever(1)
                .scheduleType(Farmaco.SCHEDULE_TYPE_CYCLE)
                .cycleOn(21)
                .cycleOff(7)
                .startDate(startCal.getTimeInMillis())
                .build();

        assertEquals(Farmaco.SCHEDULE_TYPE_CYCLE, farmaco.getScheduleType());
        assertEquals(21, farmaco.getCycleOn());
        assertEquals(7, farmaco.getCycleOff());

        java.util.Calendar testCal = java.util.Calendar.getInstance();

        // Days 1..21 (June 1..21) -> Active daily
        for (int d = 1; d <= 21; d++) {
            testCal.set(2026, java.util.Calendar.JUNE, d, 12, 0, 0);
            assertTrue("Day " + d + " should be active", farmaco.isDateActive(testCal));
        }

        // Days 22..28 (June 22..28) -> Pause (inactive)
        for (int d = 22; d <= 28; d++) {
            testCal.set(2026, java.util.Calendar.JUNE, d, 12, 0, 0);
            assertFalse("Day " + d + " should be pause", farmaco.isDateActive(testCal));
        }

        // Day 29 (June 29) -> New cycle begins (active!)
        testCal.set(2026, java.util.Calendar.JUNE, 29, 12, 0, 0);
        assertTrue("Day 29 (June 29) should be active again", farmaco.isDateActive(testCal));
    }

    @Test
    public void testDayDiffNoonNormalization() {
        java.util.Calendar c1 = java.util.Calendar.getInstance();
        c1.set(2026, java.util.Calendar.MARCH, 10, 8, 30, 0);

        java.util.Calendar c2 = java.util.Calendar.getInstance();
        c2.set(2026, java.util.Calendar.MARCH, 13, 23, 45, 0);

        long diff = Farmaco.getCalendarDayDiff(c1.getTimeInMillis(), c2.getTimeInMillis());
        assertEquals(3, diff);
    }

    @Test
    public void testWeeklyScheduleBeforeStartDate() {
        // Therapy starts on Nov 23, 2026
        java.util.Calendar startCal = java.util.Calendar.getInstance();
        startCal.set(2026, java.util.Calendar.NOVEMBER, 23, 0, 0, 0);

        List<Integer> days = new ArrayList<>(Arrays.asList(1, 1, 1, 1, 1, 1, 1)); // Every day

        Farmaco farmaco = new Farmaco.Builder()
                .nome("Aspirina")
                .addTime(8, 0)
                .days(days)
                .forever(1)
                .scheduleType(Farmaco.SCHEDULE_TYPE_WEEKLY)
                .startDate(startCal.getTimeInMillis())
                .build();

        // Nov 22, 2026 (Day before start) -> Should NOT be active (outside limit)
        java.util.Calendar beforeCal = java.util.Calendar.getInstance();
        beforeCal.set(2026, java.util.Calendar.NOVEMBER, 22, 12, 0, 0);
        assertFalse("Day before therapy start should be inactive", farmaco.isDateActive(beforeCal));

        // Nov 23, 2026 (Start day) -> Should be active
        java.util.Calendar startDayCal = java.util.Calendar.getInstance();
        startDayCal.set(2026, java.util.Calendar.NOVEMBER, 23, 12, 0, 0);
        assertTrue("Start day should be active", farmaco.isDateActive(startDayCal));

        // Nov 24, 2026 (Day after start) -> Should be active
        java.util.Calendar afterCal = java.util.Calendar.getInstance();
        afterCal.set(2026, java.util.Calendar.NOVEMBER, 24, 12, 0, 0);
        assertTrue("Day after start should be active", farmaco.isDateActive(afterCal));
    }

    @Test
    public void testTherapyLimitsDayDiff() {
        // Start date: Nov 23, 2026
        java.util.Calendar startCal = java.util.Calendar.getInstance();
        startCal.set(2026, java.util.Calendar.NOVEMBER, 23, 0, 0, 0);

        // Finish date: Nov 30, 2026
        java.util.Calendar finishCal = java.util.Calendar.getInstance();
        finishCal.set(2026, java.util.Calendar.NOVEMBER, 30, 23, 59, 59);

        // Test day 1: Nov 22, 2026 (before start limit)
        java.util.Calendar dayBefore = java.util.Calendar.getInstance();
        dayBefore.set(2026, java.util.Calendar.NOVEMBER, 22, 12, 0, 0);
        boolean isBeforeStart = Farmaco.getCalendarDayDiff(startCal.getTimeInMillis(), dayBefore.getTimeInMillis()) < 0;
        assertTrue("Nov 22 must be before start limit", isBeforeStart);

        // Test day 2: Nov 30, 2026 (on finish limit day)
        java.util.Calendar dayOnFinish = java.util.Calendar.getInstance();
        dayOnFinish.set(2026, java.util.Calendar.NOVEMBER, 30, 12, 0, 0);
        boolean isAfterFinishOnDay = Farmaco.getCalendarDayDiff(finishCal.getTimeInMillis(), dayOnFinish.getTimeInMillis()) > 0;
        assertFalse("Nov 30 must not be after finish limit", isAfterFinishOnDay);

        // Test day 3: Dec 1, 2026 (after finish limit)
        java.util.Calendar dayAfterFinish = java.util.Calendar.getInstance();
        dayAfterFinish.set(2026, java.util.Calendar.DECEMBER, 1, 12, 0, 0);
        boolean isAfterFinish = Farmaco.getCalendarDayDiff(finishCal.getTimeInMillis(), dayAfterFinish.getTimeInMillis()) > 0;
        assertTrue("Dec 1 must be after finish limit", isAfterFinish);
    }

    @Test
    public void testFutureStartDateAlarmNotExpired() {
        // Therapy starting 14 days in the future
        java.util.Calendar startCal = java.util.Calendar.getInstance();
        startCal.add(java.util.Calendar.DAY_OF_YEAR, 14);
        startCal.set(java.util.Calendar.HOUR_OF_DAY, 0);
        startCal.set(java.util.Calendar.MINUTE, 0);
        startCal.set(java.util.Calendar.SECOND, 0);
        startCal.set(java.util.Calendar.MILLISECOND, 0);

        List<Integer> days = new ArrayList<>(Arrays.asList(1, 1, 1, 1, 1, 1, 1)); // Every day

        Farmaco farmaco = new Farmaco.Builder()
                .nome("Future Therapy")
                .addTime(10, 0)
                .days(days)
                .forever(1)
                .scheduleType(Farmaco.SCHEDULE_TYPE_WEEKLY)
                .startDate(startCal.getTimeInMillis())
                .build();

        long nextAlarm = farmaco.getNextAlarm();
        assertTrue("Next alarm should not be 0 (expired) for future start date", nextAlarm > 0);

        java.util.Calendar expectedAlarm = (java.util.Calendar) startCal.clone();
        expectedAlarm.set(java.util.Calendar.HOUR_OF_DAY, 10);
        expectedAlarm.set(java.util.Calendar.MINUTE, 0);

        assertEquals("Next alarm should trigger on the start date at 10:00",
                expectedAlarm.getTimeInMillis(), nextAlarm);
        assertTrue("Therapy starting in 14 days should report isBeforeStartDate() = true",
                farmaco.isBeforeStartDate());
    }

    @Test
    public void testDistantFutureStartDateOverOneYear() {
        // Therapy starting 400 days in the future (> 365 days)
        java.util.Calendar startCal = java.util.Calendar.getInstance();
        startCal.add(java.util.Calendar.DAY_OF_YEAR, 400);
        startCal.set(java.util.Calendar.HOUR_OF_DAY, 0);
        startCal.set(java.util.Calendar.MINUTE, 0);
        startCal.set(java.util.Calendar.SECOND, 0);
        startCal.set(java.util.Calendar.MILLISECOND, 0);

        List<Integer> days = new ArrayList<>(Arrays.asList(1, 1, 1, 1, 1, 1, 1));

        Farmaco farmaco = new Farmaco.Builder()
                .nome("Distant Therapy")
                .addTime(9, 30)
                .days(days)
                .forever(1)
                .scheduleType(Farmaco.SCHEDULE_TYPE_WEEKLY)
                .startDate(startCal.getTimeInMillis())
                .build();

        long nextAlarm = farmaco.getNextAlarm();
        assertTrue("Next alarm should be found even when start date is > 365 days ahead", nextAlarm > 0);

        java.util.Calendar expectedAlarm = (java.util.Calendar) startCal.clone();
        expectedAlarm.set(java.util.Calendar.HOUR_OF_DAY, 9);
        expectedAlarm.set(java.util.Calendar.MINUTE, 30);

        assertEquals("Next alarm should jump directly to start date +400 days at 09:30",
                expectedAlarm.getTimeInMillis(), nextAlarm);
    }
}
