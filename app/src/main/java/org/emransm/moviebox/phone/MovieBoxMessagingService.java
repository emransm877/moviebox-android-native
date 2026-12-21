package org.emransm.moviebox.phone;

import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import java.util.*;

/** Data-only public alerts. A usable text alert is posted before optional art enrichment. */
public final class MovieBoxMessagingService extends FirebaseMessagingService {
    @Override public void onNewToken(String token){if(PushPreferences.enabled(this))PushPreferences.sync(this);}
    @androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
    @Override public void onMessageReceived(RemoteMessage remote){
        if(remote.getSentTime()>0&&System.currentTimeMillis()-remote.getSentTime()>48L*60*60*1000)return;
        PushPolicy message=PushPolicy.parse(remote.getData());if(message==null||!PushPreferences.eligible(this,message))return;
        synchronized(MovieBoxMessagingService.class){
            android.content.SharedPreferences preferences=PushPreferences.preferences(this);String previous=preferences.getString("delivered","");List<String> delivered=new ArrayList<>(Arrays.asList(previous.split("\\n")));if(delivered.contains(message.eventId))return;
            PushPreferences.channel(this);String nonce=java.util.UUID.randomUUID().toString();
            Intent open=new Intent(this,PhoneActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            if("episode".equals(message.type))open.setAction(Intent.ACTION_VIEW).setData(Uri.parse(message.link));else open.setAction(PushPreferences.ACTION).setData(Uri.parse("moviebox://notification/"+message.type+"/"+Uri.encode(message.eventId))).putExtra("push_type",message.type).putExtra("push_event",message.eventId).putExtra("push_nonce",nonce);
            PendingIntent target=PendingIntent.getActivity(this,message.eventId.hashCode(),open,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0));
            NotificationCompat.Builder builder=new NotificationCompat.Builder(this,PushPreferences.CHANNEL).setSmallIcon(R.drawable.ic_notification_moviebox).setContentTitle(message.title).setContentText(message.body).setStyle(new NotificationCompat.BigTextStyle().bigText(message.body)).setContentIntent(target).setAutoCancel(true).setOnlyAlertOnce(true).setPriority(NotificationCompat.PRIORITY_DEFAULT);
            boolean release="release".equals(message.type);if(release)PushArtwork.apply(builder,PushArtwork.logo(this),true,message.body);
            try{
                getSystemService(NotificationManager.class).notify(message.eventId,0,builder.build());
                delivered.add(message.eventId);android.content.SharedPreferences.Editor saved=preferences.edit();while(delivered.size()>200)saved.remove("click:"+delivered.remove(0));StringBuilder history=new StringBuilder();for(String event:delivered)if(!event.isEmpty()){if(history.length()>0)history.append('\n');history.append(event);}saved.putString("delivered",history.toString());if(!"episode".equals(message.type))saved.putString("click:"+message.eventId,nonce);saved.commit();
            }catch(SecurityException denied){return;}
            // FCM gives a short callback window. If the process is stopped here, text already exists.
            if(release||message.imageUrl.isEmpty())return;
            android.graphics.Bitmap artwork=PushArtwork.load(message.imageUrl);
            if(artwork==null||!PushPreferences.eligible(this,message)||!active(message.eventId))return;
            PushArtwork.apply(builder,artwork,false,message.body);
            try{getSystemService(NotificationManager.class).notify(message.eventId,0,builder.build());}catch(SecurityException denied){/* Permission changed while fetching. */}
        }
    }
    private boolean active(String event){try{for(android.service.notification.StatusBarNotification notice:getSystemService(NotificationManager.class).getActiveNotifications())if(event.equals(notice.getTag())&&notice.getId()==0)return true;}catch(RuntimeException unavailable){return false;}return false;}
}
