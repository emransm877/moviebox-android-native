package org.emransm.moviebox.phone;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.Map;

/**
 * Instant update push. The app subscribes to the "updates" topic; the release
 * server broadcasts to /topics/updates whenever a new build ships. On receipt we
 * post a system notification; tapping it opens the app, which then runs the
 * existing {@link UpdateNotice} GitHub check and shows the in-app update prompt.
 * No per-device token storage is needed — topic fan-out reaches every install.
 */
public final class MovieBoxMessaging extends FirebaseMessagingService {
    static final String TOPIC = "updates-phone";
    static final String CHANNEL = "moviebox-updates";
    static final String EXTRA_CHECK = "moviebox_check_update";
    private static final int NOTIFICATION_ID = 42001;

    /** Call once at app start so devices that registered before this build subscribe too. */
    static void subscribe() {
        try { FirebaseMessaging.getInstance().subscribeToTopic(TOPIC); } catch (Throwable ignored) {}
    }

    @Override public void onNewToken(String token) { subscribe(); }

    @Override public void onMessageReceived(RemoteMessage message) {
        // Respect the user's "update reminders" preference — same gate as launch checks.
        if (!UpdateNotice.enabled(this)) return;

        String title = "MovieBox update available";
        String body = "Tap to update to the latest version.";
        Map<String, String> data = message.getData();
        if (data != null) {
            if (data.get("title") != null) title = data.get("title");
            if (data.get("body") != null) body = data.get("body");
        }
        if (message.getNotification() != null) {
            if (message.getNotification().getTitle() != null) title = message.getNotification().getTitle();
            if (message.getNotification().getBody() != null) body = message.getNotification().getBody();
        }
        notifyUpdate(this, title, body);
    }

    static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager == null) return;
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL, "App updates", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Notifies you when a new MovieBox version is available.");
            manager.createNotificationChannel(channel);
        }
    }

    static void notifyUpdate(Context context, String title, String body) {
        ensureChannel(context);
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return;

        Intent open = new Intent(context, PhoneActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(EXTRA_CHECK, true);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pending = PendingIntent.getActivity(context, 0, open, flags);

        Notification notification = new NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.mipmap.phone_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pending)
                .build();
        manager.notify(NOTIFICATION_ID, notification);
    }
}
