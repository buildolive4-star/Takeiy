package com.example.takeit.alerts

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.util.concurrent.atomic.AtomicInteger

enum class TakeItAlertType(val label: String) {
    UPLOAD_LIVE("Live Upload"),
    NEW_ORDER("New Order"),
    ORDER_UPDATE("Order Update"),
    OFFER_ALERT("Offer & Promo")
}

data class TakeItAppNotification(
    val id: String,
    val title: String,
    val body: String,
    val type: TakeItAlertType,
    val timestampMs: Long = System.currentTimeMillis(),
    val unread: Boolean = true
)

object TakeItAlertNotifier {

    private const val CHANNEL_UPLOADS = "samosa_party_upload_alerts_v2"
    private const val CHANNEL_ORDERS = "samosa_party_order_alerts_v2"
    private val notificationIdCounter = AtomicInteger(1000)

    private val UPLOAD_VIBRATION_PATTERN = longArrayOf(0, 320, 110, 420, 110, 480)
    private val UPLOAD_VIBRATION_AMPLITUDES = intArrayOf(0, 255, 0, 255, 0, 255)

    private val ORDER_VIBRATION_PATTERN = longArrayOf(0, 450, 130, 500, 130, 580)
    private val ORDER_VIBRATION_AMPLITUDES = intArrayOf(0, 255, 0, 255, 0, 255)

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val uploadChannel = NotificationChannel(
            CHANNEL_UPLOADS,
            "Live Uploads & New Menu Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Instant sound & strong vibration when Admin uploads restaurants, dishes, banners or offers"
            enableVibration(true)
            vibrationPattern = UPLOAD_VIBRATION_PATTERN
            enableLights(true)
            setSound(soundUri, audioAttrs)
        }

        val orderChannel = NotificationChannel(
            CHANNEL_ORDERS,
            "Live Order & Dispatch Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Urgent sound & strong vibration for new customer orders and live delivery updates"
            enableVibration(true)
            vibrationPattern = ORDER_VIBRATION_PATTERN
            enableLights(true)
            setSound(soundUri, audioAttrs)
        }

        manager.createNotificationChannel(uploadChannel)
        manager.createNotificationChannel(orderChannel)
    }

    fun triggerStrongVibration(context: Context, urgent: Boolean = false) {
        try {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return

            val pattern = if (urgent) ORDER_VIBRATION_PATTERN else UPLOAD_VIBRATION_PATTERN
            val amps = if (urgent) ORDER_VIBRATION_AMPLITUDES else UPLOAD_VIBRATION_AMPLITUDES

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = if (vibrator.hasAmplitudeControl()) {
                    VibrationEffect.createWaveform(pattern, amps, -1)
                } else {
                    VibrationEffect.createWaveform(pattern, -1)
                }
                vibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, -1)
            }
        } catch (e: Exception) {
            Log.w("TakeItAlertNotifier", "Vibration failed: ${e.message}")
        }
    }

    fun playAlertSound(context: Context, urgent: Boolean = false) {
        try {
            val soundUri = RingtoneManager.getDefaultUri(
                if (urgent) RingtoneManager.TYPE_NOTIFICATION else RingtoneManager.TYPE_NOTIFICATION
            ) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)

            if (soundUri != null) {
                val ringtone = RingtoneManager.getRingtone(context, soundUri)
                if (ringtone != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        ringtone.audioAttributes = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    }
                    ringtone.play()
                }
            }
        } catch (e: Exception) {
            Log.w("TakeItAlertNotifier", "Ringtone play fallback: ${e.message}")
        }

        // Crisp audible chime via ToneGenerator so alerts are always clearly heard even on minimal notification tones
        try {
            val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100)
            val toneType = if (urgent) ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD else ToneGenerator.TONE_PROP_BEEP2
            toneGen.startTone(toneType, if (urgent) 420 else 320)
            Handler(Looper.getMainLooper()).postDelayed({
                try {
                    toneGen.release()
                } catch (_: Exception) {
                }
            }, 600L)
        } catch (e: Exception) {
            Log.w("TakeItAlertNotifier", "ToneGenerator skipped: ${e.message}")
        }
    }

    fun notifyWithSoundAndVibration(
        context: Context,
        title: String,
        body: String,
        type: TakeItAlertType
    ) {
        ensureChannels(context)
        val isUrgent = type == TakeItAlertType.NEW_ORDER || type == TakeItAlertType.UPLOAD_LIVE
        triggerStrongVibration(context, urgent = isUrgent)
        playAlertSound(context, urgent = type == TakeItAlertType.NEW_ORDER)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        try {
            val channelId = if (type == TakeItAlertType.NEW_ORDER || type == TakeItAlertType.ORDER_UPDATE) {
                CHANNEL_ORDERS
            } else {
                CHANNEL_UPLOADS
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationIdCounter.incrementAndGet(),
                launchIntent,
                pendingFlags
            )

            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.img_samosa_party_icon)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setVibrate(if (isUrgent) ORDER_VIBRATION_PATTERN else UPLOAD_VIBRATION_PATTERN)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            NotificationManagerCompat.from(context).notify(
                notificationIdCounter.incrementAndGet(),
                notification
            )
        } catch (e: Exception) {
            Log.w("TakeItAlertNotifier", "System notification post failed: ${e.message}")
        }
    }
}
