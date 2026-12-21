package org.emransm.moviebox.phone;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.view.Window;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.core.app.NotificationManagerCompat;
import com.google.android.gms.common.GoogleApiAvailabilityLight;
import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.FirebaseMessaging;
import java.lang.ref.WeakReference;
import java.util.*;

/** Firebase stays opt-in. Preference changes never download updates or interrupt playback. */
final class PushPreferences {
    static final String STORE="moviebox-push-v1",CHANNEL="moviebox_updates",ACTION="org.emransm.moviebox.phone.OPEN_PUSH";
    static final String RELEASE="moviebox_native_android_updates",DAILY="moviebox_native_daily";
    static final int PERMISSION_REQUEST=1103;
    private static WeakReference<CheckBox> permissionToggle=new WeakReference<>(null);
    private PushPreferences(){}
    static SharedPreferences preferences(Context context){return context.getSharedPreferences(STORE,Context.MODE_PRIVATE);}
    static boolean enabled(Context context){return preferences(context).getBoolean("enabled",false);}
    static boolean permission(Context context){return Build.VERSION.SDK_INT<33||context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED;}
    static boolean available(Context context){try{return BuildConfig.FIREBASE_CONFIGURED&&GoogleApiAvailabilityLight.getInstance().isGooglePlayServicesAvailable(context)==0&&!FirebaseApp.getApps(context).isEmpty();}catch(RuntimeException unavailable){return false;}}
    static void initialize(Context context){sync(context);}
    static void channel(Context context){if(Build.VERSION.SDK_INT>=26){NotificationChannel channel=new NotificationChannel(CHANNEL,"MovieBox alerts",NotificationManager.IMPORTANCE_DEFAULT);channel.setDescription("Optional app updates, followed shows and daily roundups");context.getSystemService(NotificationManager.class).createNotificationChannel(channel);}}
    static void sync(Context context){
        PushFollowRegistry.sync(context);
        SharedPreferences preferences=preferences(context);if(!available(context))return;
        try{
            FirebaseMessaging messaging=FirebaseMessaging.getInstance();boolean active=enabled(context)&&permission(context)&&NotificationManagerCompat.from(context).areNotificationsEnabled();
            if(!active){if(preferences.getBoolean("ever_enabled",false)){messaging.setAutoInitEnabled(false);messaging.deleteToken();preferences.edit().remove("subscribed").apply();}return;}
            channel(context);preferences.edit().putBoolean("ever_enabled",true).apply();messaging.setAutoInitEnabled(true);
            Set<String> desired=new HashSet<>();if(preferences.getBoolean("updates",true)&&UpdateNotice.enabled(context))desired.add(RELEASE);if(preferences.getBoolean("daily",false))desired.add(DAILY);
            if(preferences.getBoolean("followed",false))for(String id:preferences.getStringSet("shows",Collections.emptySet()))if(id.matches("[1-9][0-9]{0,19}"))desired.add("moviebox_show_"+id);
            Set<String> previous=new HashSet<>(preferences.getStringSet("subscribed",Collections.emptySet()));
            for(String topic:previous)if(!desired.contains(topic))messaging.unsubscribeFromTopic(topic).addOnSuccessListener(ignored->{Set<String> current=new HashSet<>(preferences.getStringSet("subscribed",Collections.emptySet()));current.remove(topic);preferences.edit().putStringSet("subscribed",current).apply();});
            for(String topic:desired)messaging.subscribeToTopic(topic).addOnSuccessListener(ignored->{if(enabled(context)){Set<String> current=new HashSet<>(preferences.getStringSet("subscribed",Collections.emptySet()));current.add(topic);preferences.edit().putStringSet("subscribed",current).apply();}});
        }catch(RuntimeException unavailable){/* Missing/broken Play services never blocks browsing. */}
    }
    static boolean isFollowed(Context context,String id){return preferences(context).getStringSet("shows",Collections.emptySet()).contains(id);}
    static void toggleFollow(Activity activity,String id,String title){
        if(id==null||!id.matches("[1-9][0-9]{0,19}"))return;SharedPreferences preferences=preferences(activity);Set<String> shows=new HashSet<>(preferences.getStringSet("shows",Collections.emptySet()));boolean adding=!shows.remove(id);if(adding){if(shows.size()>=200){Toast.makeText(activity,"You can follow up to 200 shows.",Toast.LENGTH_SHORT).show();return;}shows.add(id);}
        preferences.edit().putStringSet("shows",shows).putBoolean("followed",true).apply();sync(activity);Toast.makeText(activity,adding?(enabled(activity)?"Following show. Alerts will start once connected.":"Show followed. Enable notifications in Me to receive alerts."):"Show alerts off.",Toast.LENGTH_LONG).show();
    }
    private static void requestEnabled(Activity activity,CheckBox control,boolean checked){
        if(!checked){preferences(activity).edit().putBoolean("enabled",false).apply();sync(activity);return;}
        if(!available(activity)){control.setChecked(false);Toast.makeText(activity,"Push alerts need configured Google Play services. In-app update checks still work.",Toast.LENGTH_LONG).show();return;}
        if(!permission(activity)){preferences(activity).edit().putBoolean("permission_pending",true).apply();permissionToggle=new WeakReference<>(control);activity.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},PERMISSION_REQUEST);return;}
        preferences(activity).edit().putBoolean("enabled",true).apply();sync(activity);if(!NotificationManagerCompat.from(activity).areNotificationsEnabled())Toast.makeText(activity,"Notifications are blocked in Android settings.",Toast.LENGTH_LONG).show();
    }
    static boolean permissionResult(Activity activity,int code,int[] results){if(code!=PERMISSION_REQUEST)return false;if(!preferences(activity).getBoolean("permission_pending",false))return true;boolean granted=results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED;preferences(activity).edit().putBoolean("enabled",granted).remove("permission_pending").apply();CheckBox box=permissionToggle.get();permissionToggle.clear();if(box!=null)box.setChecked(granted);sync(activity);if(!granted)Toast.makeText(activity,"Notifications stay off. You can enable them later in Android settings.",Toast.LENGTH_LONG).show();return true;}
    static boolean eligible(Context context,PushPolicy message){SharedPreferences preferences=preferences(context);if(!enabled(context)||!permission(context)||!NotificationManagerCompat.from(context).areNotificationsEnabled())return false;if("release".equals(message.type))return preferences.getBoolean("updates",true)&&UpdateNotice.enabled(context)&&Updates.newer(message.eventId.substring(8),BuildConfig.VERSION_NAME);if("daily".equals(message.type))return preferences.getBoolean("daily",false);return "episode".equals(message.type)&&preferences.getBoolean("followed",false)&&isFollowed(context,message.subjectId);}
    static String navigation(Context context,Intent intent){
        if(intent==null||!ACTION.equals(intent.getAction()))return "";String type=intent.getStringExtra("push_type"),event=intent.getStringExtra("push_event"),nonce=intent.getStringExtra("push_nonce");
        if(event==null||event.length()>100||nonce==null)return "";SharedPreferences preferences=preferences(context);String expected=preferences.getString("click:"+event,"");if(expected.isEmpty()||!expected.equals(nonce))return "";
        String result="";if("release".equals(type)&&event.matches("release:(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)"))result="release";else if("daily".equals(type)&&PushPolicy.dailyEvent(event))result="daily";
        if(!result.isEmpty())preferences.edit().remove("click:"+event).apply();return result;
    }
    static void show(Activity activity,int bg,int panel,int ink,int accent,int secondary){
        Dialog dialog=new Dialog(activity);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);ScrollView scroll=new ScrollView(activity);scroll.setVerticalScrollBarEnabled(false);LinearLayout body=new LinearLayout(activity);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(activity,20),dp(activity,20),dp(activity,20),dp(activity,16));body.setBackgroundColor(panel);TextView title=new TextView(activity);title.setText("Notifications");title.setTextSize(23);title.setTextColor(ink);body.addView(title);TextView note=new TextView(activity);note.setText("Optional alerts use Google Firebase. Google receives an app installation identifier and topic subscriptions. Our notification service receives a random installation ID, followed show IDs and your roundup preference. No advertising or Analytics SDK is added. Android controls delivery and permissions.");note.setTextColor(secondary);note.setTextSize(14);note.setPadding(0,dp(activity,12),0,dp(activity,16));body.addView(note);
        SharedPreferences preferences=preferences(activity);CheckBox master=toggle(activity,"Allow notifications",enabled(activity),ink);master.setOnCheckedChangeListener((button,checked)->requestEnabled(activity,master,checked));body.addView(master);
        addToggle(activity,body,"App update alerts","updates",true,ink);addToggle(activity,body,"Followed-show alerts","followed",false,ink);addToggle(activity,body,"Daily roundup (7 PM Bangladesh time)","daily",false,ink);
        TextView followed=new TextView(activity);followed.setText(preferences.getStringSet("shows",Collections.emptySet()).size()+" followed shows. Use the alert button on a series to follow it.");followed.setTextColor(secondary);followed.setPadding(0,dp(activity,12),0,dp(activity,12));body.addView(followed);
        TextView connection=new TextView(activity);connection.setTextColor(secondary);connection.setPadding(0,0,0,dp(activity,10));body.addView(connection);
        android.os.Handler refresh=new android.os.Handler(android.os.Looper.getMainLooper());Runnable updateStatus=new Runnable(){public void run(){if(!dialog.isShowing())return;String value=connectionText(activity);if(!value.contentEquals(connection.getText()))connection.setText(value);refresh.postDelayed(this,1000);}};
        Button retry=new Button(activity);retry.setText("Check connection");retry.setAllCaps(false);retry.setTextColor(accent);retry.setOnClickListener(v->{retry.setEnabled(false);connection.setText("Checking connection...");sync(activity);refresh.postDelayed(()->{if(dialog.isShowing()){connection.setText(connectionText(activity));retry.setEnabled(true);}},1000);});body.addView(retry);
        Button stop=new Button(activity);stop.setText("Unfollow all shows");stop.setAllCaps(false);stop.setTextColor(accent);stop.setOnClickListener(v->new AlertDialog.Builder(activity).setTitle("Unfollow all shows?").setMessage("This stops new-episode alerts for your followed shows. My list and progress are kept.").setNegativeButton("Cancel",null).setPositiveButton("Unfollow",(d,w)->{preferences.edit().putStringSet("shows",Collections.emptySet()).apply();sync(activity);dialog.dismiss();show(activity,bg,panel,ink,accent,secondary);}).show());body.addView(stop);
        Button done=new Button(activity);done.setText("Done");done.setAllCaps(false);done.setTextColor(accent);done.setOnClickListener(v->dialog.dismiss());body.addView(done);scroll.addView(body);dialog.setContentView(scroll);dialog.setOnDismissListener(ignored->refresh.removeCallbacksAndMessages(null));dialog.show();refresh.post(updateStatus);if(dialog.getWindow()!=null)dialog.getWindow().setLayout(Math.min(dp(activity,480),activity.getResources().getDisplayMetrics().widthPixels-dp(activity,32)),Math.min(dp(activity,650),Math.round(activity.getResources().getDisplayMetrics().heightPixels*.86f)));
    }
    private static String connectionText(Context context){if(!enabled(context))return "Turn on notifications to receive show alerts.";if(!permission(context)||!NotificationManagerCompat.from(context).areNotificationsEnabled())return "Allow notifications in Android settings.";if(!available(context))return "Google Play services is needed for push alerts.";if(!preferences(context).getBoolean("followed",false)||preferences(context).getStringSet("shows",Collections.emptySet()).isEmpty())return "Follow a series to receive new-episode alerts.";String state=PushFollowRegistry.status(context);if("Connected".equals(state))return "Show alerts connected.";if("Connection not configured".equals(state))return "Show alerts are not configured yet.";return "Connection pending. Tap Check connection to try again.";}
    private static void addToggle(Activity activity,LinearLayout body,String label,String key,boolean fallback,int ink){SharedPreferences preferences=preferences(activity);CheckBox box=toggle(activity,label,preferences.getBoolean(key,fallback),ink);box.setOnCheckedChangeListener((v,checked)->{preferences.edit().putBoolean(key,checked).apply();sync(activity);});body.addView(box);}
    private static CheckBox toggle(Activity activity,String title,boolean checked,int ink){CheckBox box=new CheckBox(activity);box.setText(title);box.setTextColor(ink);box.setMinHeight(dp(activity,48));box.setChecked(checked);return box;}
    private static int dp(Context context,int value){return Math.round(value*context.getResources().getDisplayMetrics().density);}
}
