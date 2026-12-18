package swimminsparrow.ricordamelo.services;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import swimminsparrow.ricordamelo.config.Constants;
import swimminsparrow.ricordamelo.core.notification.AppNotificationManager;
import swimminsparrow.ricordamelo.core.utils.SpockLogger;

public class ReminderReceiver extends BroadcastReceiver {

    public static final String ACTION_ALARM_TRIGGER = "swimminsparrow.ricordamelo.ACTION_ALARM_TRIGGER";
    public static final String ACTION_SNOOZE_TRIGGER = "swimminsparrow.ricordamelo.ACTION_SNOOZE_TRIGGER";
    public static final String ACTION_ALARM_NOTIFICATION_SWIPED = "swimminsparrow.ricordamelo.ACTION_ALARM_NOTIFICATION_SWIPED";
    public static final String ACTION_SOS_NOTIFICATION_SWIPED = "swimminsparrow.ricordamelo.ACTION_SOS_NOTIFICATION_SWIPED";

    private static volatile String lastTriggeredKey = "";
    private static volatile long lastTriggeredTimestamp = 0L;

    private Context context;

    @Override
    public void onReceive(Context context, Intent intent) {
        this.context = context;

        if (intent != null) {
            String action = intent.getAction();
            if (ACTION_ALARM_NOTIFICATION_SWIPED.equals(action)) {
                int id = intent.getIntExtra("ID", -1);
                String orario = intent.getStringExtra("Orario");
                if (swimminsparrow.ricordamelo.core.utils.AlarmRinger.getInstance().isRinging()) {
                    AppNotificationManager.getInstance().snoozeAlarm(context, id, orario, 15);
                }
                return;
            } else if (ACTION_SOS_NOTIFICATION_SWIPED.equals(action)) {
                if (swimminsparrow.ricordamelo.core.utils.AlarmRinger.getInstance().isRinging()) {
                    String username = intent.getStringExtra("username");
                    String topic = intent.getStringExtra("topic");
                    String message = intent.getStringExtra("message");
                    AppNotificationManager.getInstance().showSosAlert(context, username, topic, message != null ? message : "");
                }
                return;
            }

            // Handle incoming SOS alert trigger (e.g. from test or external dispatch)
            if (intent.getBooleanExtra("is_sos_alert", false)) {
                String testMessage = context.getString(swimminsparrow.ricordamelo.R.string.sos_simulated_alert_msg);
                AppNotificationManager.getInstance().showSosAlert(context, "Mariomoto (Test)", "test_topic", testMessage);
                return;
            }
        }

        int idRicevuto = intent != null ? intent.getIntExtra("ID", -1) : -1;
        String orario = intent != null ? intent.getStringExtra("Orario") : null;

        long nowMs = System.currentTimeMillis();
        String currentTriggerKey = idRicevuto + "_" + (orario != null ? orario : "");
        if (currentTriggerKey.equals(lastTriggeredKey) && (nowMs - lastTriggeredTimestamp) < Constants.ALARM_TRIGGER_GRACE_PERIOD_MS) {
            SpockLogger.info(this.getClass().getSimpleName(),
                    "Dropping duplicate rapid alarm trigger {ID: " + idRicevuto + ", Orario: " + orario + "}");
            return;
        }
        lastTriggeredKey = currentTriggerKey;
        lastTriggeredTimestamp = nowMs;

        SpockLogger.info(this.getClass().getSimpleName(),
                "Alarm received {ID: " + idRicevuto + ", Orario: " + orario + "}");

        // Wake screen & CPU for full screen alarm
        try {
            android.os.PowerManager pm = (android.os.PowerManager) context.getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                android.os.PowerManager.WakeLock wakeLock = pm.newWakeLock(
                        android.os.PowerManager.FULL_WAKE_LOCK |
                                android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP |
                                android.os.PowerManager.ON_AFTER_RELEASE,
                        "Ricordamelo:AlarmWakeLock");
                wakeLock.acquire(5000);
            }
        } catch (Exception e) {
            SpockLogger.errorLogWithToast(context, ReminderReceiver.class, "WakeLock error", e);
        }

        // 1. Show notification via AppNotificationManager
        AppNotificationManager.getInstance().showAlarmNotification(context, idRicevuto, orario);

        // 1.5. TTS Readout
        if (swimminsparrow.ricordamelo.core.data.SettingsDB.getInstance(context).getTTSMode()) {
            String alarmName = resolveTtsAlarmName(context, idRicevuto);
            if (alarmName != null && !alarmName.isEmpty()) {
                String speakText = buildTtsSpeakText(context, alarmName);
                swimminsparrow.ricordamelo.PillSOS.getTtsManager(context).speakRepeating(speakText, 15000L);
            }
        }

        // 1.8. Schedule Missed Alarm alert (active by default if SOS contacts are configured)
        if (swimminsparrow.ricordamelo.core.data.SettingsDB.getInstance(context).isSOSSendEnabled()) {
            Intent missedIntent = new Intent(context, MissedAlarmReceiver.class);
            missedIntent.putExtra("ID", idRicevuto);
            PendingIntent missedPending = swimminsparrow.ricordamelo.core.utils.PendingIntentHelper
                    .getBroadcast(context, idRicevuto, missedIntent, true);

            android.app.AlarmManager alarmManager = (android.app.AlarmManager) context
                    .getSystemService(Context.ALARM_SERVICE);
            long alarmDurationMs = swimminsparrow.ricordamelo.core.data.SettingsDB.getInstance(context)
                    .getAlarmDuration();
            long triggerTime = System.currentTimeMillis() + alarmDurationMs;
            if (alarmManager != null) {
                alarmManager.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, triggerTime, missedPending);
            }
        }

        // 2. Reschedule all alarms for next occurrence in background thread
        final BroadcastReceiver.PendingResult pendingResult = goAsync();
        swimminsparrow.ricordamelo.core.utils.AppExecutors.getInstance().diskIO().execute(() -> {
            try {
                ReminderScheduler.refreshAlarms(context.getApplicationContext());
            } finally {
                pendingResult.finish();
            }
        });
    }

    /**
     * Resolves the alarm name to speak via TTS, falling back to the test alarm
     * title when triggered by the Test Alarm Notification flow.
     */
    static String resolveTtsAlarmName(Context context, int alarmId) {
        if (alarmId == Constants.TEST_ALARM_NOTIFICATION_ID) {
            return context.getString(swimminsparrow.ricordamelo.R.string.test_alarm_title);
        }
        swimminsparrow.ricordamelo.core.data.models.Farmaco farmaco = swimminsparrow.ricordamelo.core.data.dao.FarmacoDao
                .getInstance(context).getById(alarmId);
        return farmaco != null ? farmaco.getNome() : null;
    }

    /**
     * Builds the text spoken by TTS for an alarm, optionally prepending the localized
     * "It is time for" prefix according to user settings.
     */
    static String buildTtsSpeakText(Context context, String alarmName) {
        if (swimminsparrow.ricordamelo.core.data.SettingsDB.getInstance(context).isTTSPrefixEnabled()) {
            return context.getString(swimminsparrow.ricordamelo.R.string.tts_reminder_text, alarmName);
        }
        return alarmName;
    }
}
