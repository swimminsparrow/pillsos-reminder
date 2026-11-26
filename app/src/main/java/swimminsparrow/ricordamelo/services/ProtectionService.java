package swimminsparrow.ricordamelo.services;

import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.TriggerEvent;
import android.hardware.TriggerEventListener;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import java.util.List;

import swimminsparrow.ricordamelo.R;
import swimminsparrow.ricordamelo.config.Constants;
import swimminsparrow.ricordamelo.core.data.SettingsDB;
import swimminsparrow.ricordamelo.core.ntfy.NtfyManager;
import swimminsparrow.ricordamelo.core.protection.FallAlertController;
import swimminsparrow.ricordamelo.core.protection.FallDetector;
import swimminsparrow.ricordamelo.core.sos.SOSContact;
import swimminsparrow.ricordamelo.core.sos.SOSContactsManager;
import swimminsparrow.ricordamelo.core.utils.SpockLogger;
import swimminsparrow.ricordamelo.ui.alarms.MainActivity;

/**
 * Unified background protection service that combines:
 * 1. SOS Network listening (Ntfy SSE stream - remoteMessaging)
 * 2. Fall Detection accelerometer monitoring (Sensor - health)
 *
 * Keeps exactly ONE persistent notification in the status bar/drawer.
 */
public class ProtectionService extends Service implements SensorEventListener {

    private static final String TAG = "ProtectionService";

    private SensorManager sensorManager;
    private Sensor accelerometer;
    private boolean isSensorRegistered = false;
    private static final int SENSOR_BATCH_LATENCY_US = 50_000; // 50ms hardware FIFO batching to allow CPU sleep
    private Sensor significantMotionSensor;
    private TriggerEventListener sigMotionListener;
    private boolean isStationaryMode = false;
    private long lastMovementTimestamp = 0L;
    private static final long STATIONARY_TIMEOUT_MS = 5 * 60 * 1000L; // 5 minutes of stillness before switching to SignificantMotion
    private static final double MOVEMENT_THRESHOLD_DELTA_G = 0.15; // Deviation from 1.0G considered movement
    private static final double GRAVITY_EARTH = SensorManager.GRAVITY_EARTH;

    private FallDetector fallDetector;

    /**
     * Starts or updates the ProtectionService.
     */
    public static void startOrUpdate(Context context) {
        if (context == null) return;
        Context appContext = context.getApplicationContext();
        Intent intent = new Intent(appContext, ProtectionService.class);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appContext.startForegroundService(intent);
            } else {
                appContext.startService(intent);
            }
        } catch (Exception e) {
            SpockLogger.error(TAG, "Failed to start ProtectionService: " + e.getMessage());
        }
    }

    /**
     * Synchronizes service state: starts if at least one protection module is active,
     * stops if neither is enabled.
     */
    public static void sync(Context context) {
        if (context == null) return;
        boolean fallActive = SettingsDB.getInstance(context).getFallDetectionMode();
        boolean sosActive = SOSContactsManager.hasConfiguredContacts(context);

        if (fallActive || sosActive) {
            startOrUpdate(context);
        } else {
            try {
                context.stopService(new Intent(context, ProtectionService.class));
            } catch (Exception e) {
                SpockLogger.error(TAG, "Failed to stop ProtectionService: " + e.getMessage());
            }
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager != null) {
            accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
                significantMotionSensor = sensorManager.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION);
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
            sigMotionListener = new TriggerEventListener() {
                @Override
                public void onTrigger(TriggerEvent event) {
                    SpockLogger.info(TAG, "Significant motion detected! Resuming continuous fall detection accelerometer.");
                    isStationaryMode = false;
                    lastMovementTimestamp = System.currentTimeMillis();
                    resumeAccelerometer();
                }
            };
        }

        // Start immediate foreground notification to avoid ForegroundServiceDidNotStartInTimeException
        boolean fallActive = SettingsDB.getInstance(this).getFallDetectionMode();
        boolean sosActive = SOSContactsManager.hasConfiguredContacts(this);
        updateForegroundNotification(fallActive, sosActive);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        boolean fallActive = SettingsDB.getInstance(this).getFallDetectionMode();
        List<SOSContact> contacts = SOSContactsManager.getContacts(getApplicationContext());
        boolean sosActive = !contacts.isEmpty();

        // 1. If neither module is active, stop self immediately
        if (!fallActive && !sosActive) {
            updateSensorState(false);
            swimminsparrow.ricordamelo.core.sos.ConnectionRequestManager.stopListening();
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }

        // 2. SOS Network: strictly require configured contacts before starting any networking
        if (sosActive) {
            swimminsparrow.ricordamelo.core.sos.ConnectionRequestManager.startListening(getApplicationContext());

            for (SOSContact c : contacts) {
                if (c.getTopic() != null && !c.getTopic().isEmpty()) {
                    NtfyManager ntfy = NtfyManager.getInstance(getApplicationContext(), c.getTopic());
                    if (ntfy != null) ntfy.startReceiving();
                }
            }

            String myUuid = SettingsDB.getInstance(getApplicationContext()).getUserUUID();
            if (myUuid != null && !myUuid.isEmpty()) {
                NtfyManager ntfy = NtfyManager.getInstance(getApplicationContext(), myUuid);
                if (ntfy != null) ntfy.startReceiving();
            }
        } else {
            // No contacts: ensure background network listeners are stopped
            swimminsparrow.ricordamelo.core.sos.ConnectionRequestManager.stopListening();
            String myUuid = SettingsDB.getInstance(getApplicationContext()).getUserUUID();
            if (myUuid != null && !myUuid.isEmpty()) {
                NtfyManager ntfy = NtfyManager.getInstance(getApplicationContext(), myUuid);
                if (ntfy != null) ntfy.stopReceiving();
            }
        }

        // 3. Update Fall Detection sensor listener
        updateSensorState(fallActive);

        // 4. Update notification text and foreground service types
        updateForegroundNotification(fallActive, sosActive);

        return START_STICKY;
    }

    private void updateSensorState(boolean shouldBeActive) {
        if (sensorManager == null) {
            sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        }
        if (sensorManager != null && accelerometer == null) {
            accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }

        if (fallDetector == null) {
            fallDetector = new FallDetector(new FallDetector.Listener() {
                @Override
                public void onFallCandidateDetected() {
                    SpockLogger.info(TAG, "Possibile impatto rilevato, avvio verifica immobilità...");
                }

                @Override
                public void onFallConfirmed() {
                    SpockLogger.info(TAG, "Caduta confermata dal sensore! Avvio procedura di pre-allarme...");
                    handleFallDetected();
                }

                @Override
                public void onFallDiscarded(String reason) {
                    SpockLogger.info(TAG, "Allarme caduta scartato (falso positivo evitato): " + reason);
                }
            });
        }

        if (shouldBeActive && !isSensorRegistered && sensorManager != null && accelerometer != null) {
            resumeAccelerometer();
            lastMovementTimestamp = System.currentTimeMillis();
            isStationaryMode = false;
        } else if (!shouldBeActive && (isSensorRegistered || isStationaryMode) && sensorManager != null) {
            pauseAccelerometer();
            cancelSignificantMotionTrigger();
            isStationaryMode = false;
            if (fallDetector != null) {
                fallDetector.reset();
            }
            SpockLogger.info(TAG, "Fall detection sensor completely unregistered");
        }
    }

    private void resumeAccelerometer() {
        if (!isSensorRegistered && sensorManager != null && accelerometer != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME, SENSOR_BATCH_LATENCY_US);
            } else {
                sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME);
            }
            isSensorRegistered = true;
            SpockLogger.info(TAG, "Fall detection sensor registered (batch latency: " + SENSOR_BATCH_LATENCY_US + "us)");
        }
    }

    private void pauseAccelerometer() {
        if (isSensorRegistered && sensorManager != null) {
            sensorManager.unregisterListener(this);
            isSensorRegistered = false;
        }
    }

    private void switchToStationaryMode() {
        if (isStationaryMode || !isSensorRegistered) return;
        if (significantMotionSensor == null || sigMotionListener == null) return;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.JELLY_BEAN_MR2) return;

        pauseAccelerometer();
        boolean armed = sensorManager.requestTriggerSensor(sigMotionListener, significantMotionSensor);
        if (armed) {
            isStationaryMode = true;
            SpockLogger.info(TAG, "Device stationary for 5 min: switched accelerometer OFF, armed SignificantMotion sensor.");
        } else {
            // If requestTriggerSensor failed, remain on accelerometer
            resumeAccelerometer();
        }
    }

    private void cancelSignificantMotionTrigger() {
        if (isStationaryMode && sensorManager != null && significantMotionSensor != null && sigMotionListener != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
                sensorManager.cancelTriggerSensor(sigMotionListener, significantMotionSensor);
            }
            isStationaryMode = false;
        }
    }

    private void updateForegroundNotification(boolean fallActive, boolean sosActive) {
        Intent notificationIntent = new Intent(this, MainActivity.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, notificationIntent, flags);

        String contentText;
        if (fallActive && sosActive) {
            contentText = getString(R.string.protection_service_both);
        } else if (fallActive) {
            contentText = getString(R.string.protection_service_fall);
        } else if (sosActive) {
            contentText = getString(R.string.protection_service_sos);
        } else {
            contentText = getString(R.string.notification_subtitle);
        }

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, Constants.SERVICE_CHANNEL_ID)
                .setContentTitle(getString(R.string.app_name))
                .setContentText(contentText)
                .setSmallIcon(R.drawable.icon)
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setBadgeIconType(NotificationCompat.BADGE_ICON_NONE)
                .setLocalOnly(true)
                .setAutoCancel(false)
                .setOngoing(true);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            int serviceType = 0;
            if (sosActive) {
                serviceType |= ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING;
            }
            if (fallActive) {
                serviceType |= ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH;
            }
            if (serviceType == 0) {
                serviceType = ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING;
            }
            try {
                startForeground(Constants.PROTECTION_NOTIFICATION_ID, builder.build(), serviceType);
            } catch (Exception e) {
                SpockLogger.error(TAG, "Failed startForeground with type " + serviceType + ": " + e.getMessage());
                // Fallback to REMOTE_MESSAGING (permitted on boot/background without while-in-use sensor requirements)
                try {
                    startForeground(Constants.PROTECTION_NOTIFICATION_ID, builder.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING);
                } catch (Exception ex) {
                    SpockLogger.error(TAG, "Fallback startForeground failed: " + ex.getMessage());
                }
            }
        } else {
            try {
                startForeground(Constants.PROTECTION_NOTIFICATION_ID, builder.build());
            } catch (Exception e) {
                SpockLogger.error(TAG, "startForeground failed: " + e.getMessage());
            }
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER && fallDetector != null) {
            double impactThreshold = SettingsDB.getInstance(this).getFallDetectionImpactThreshold();
            fallDetector.setImpactThreshold(impactThreshold);
            long now = System.currentTimeMillis();
            fallDetector.processSample(event.values[0], event.values[1], event.values[2], now);

            // Track stillness vs active movement to switch to SignificantMotion when stationary
            if (significantMotionSensor != null) {
                double ax = event.values[0] / GRAVITY_EARTH;
                double ay = event.values[1] / GRAVITY_EARTH;
                double az = event.values[2] / GRAVITY_EARTH;
                double totalG = Math.sqrt(ax * ax + ay * ay + az * az);

                if (Math.abs(totalG - 1.0) > MOVEMENT_THRESHOLD_DELTA_G) {
                    lastMovementTimestamp = now;
                } else if (lastMovementTimestamp > 0 && (now - lastMovementTimestamp) > STATIONARY_TIMEOUT_MS) {
                    // Only transition to stationary if fallDetector is currently in IDLE
                    if (fallDetector.getState() == FallDetector.State.IDLE) {
                        switchToStationaryMode();
                    }
                }
            }
        }
    }

    private void handleFallDetected() {
        SpockLogger.info(TAG, "Caduta rilevata! Lancio countdown pre-allarme...");
        FallAlertController.getInstance().startAlert(this);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        updateSensorState(false);
        swimminsparrow.ricordamelo.core.sos.ConnectionRequestManager.stopListening();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
