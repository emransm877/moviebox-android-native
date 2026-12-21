package org.emransm.moviebox.phone;
import android.content.*;
import android.os.Build;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.messaging.FirebaseMessaging;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;
/** Explicit emulator-only real transport observation. Run separately with AndroidJUnitRunner. */
@RunWith(AndroidJUnit4.class)
public class LivePushRegistrationObservation {
 @Test public void observe()throws Exception{
  assertTrue("Never run real push QA on owner phone",Build.FINGERPRINT.contains("generic")||Build.MODEL.contains("Emulator")||Build.HARDWARE.contains("ranchu")||Build.HARDWARE.contains("goldfish"));
  Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();File backup=new File(c.getCacheDir(),"live-push-preferences.bin");SharedPreferences p=PushPreferences.preferences(c);String stage=InstrumentationRegistry.getArguments().getString("stage","prepare");
  if("cleanup".equals(stage)){assertTrue(backup.isFile());try(ObjectInputStream in=new ObjectInputStream(new FileInputStream(backup))){PushScenarios.restore(p,(Map<String,?>)in.readObject());}assertTrue(backup.delete());PushPreferences.sync(c);if(!PushPreferences.enabled(c)){FirebaseMessaging.getInstance().setAutoInitEnabled(false);Tasks.await(FirebaseMessaging.getInstance().deleteToken(),30,TimeUnit.SECONDS);}File tokenFile=new File(c.getExternalFilesDir(null),"qa-fcm-token.txt");if(tokenFile.exists())assertTrue(tokenFile.delete());c.getSystemService(android.app.NotificationManager.class).cancelAll();return;}
  if("registry".equals(stage)){long started=System.currentTimeMillis();PushPreferences.sync(c);android.content.SharedPreferences registry=c.getSharedPreferences("moviebox-follow-registry-v1",0);long deadline=started+15000;while(System.currentTimeMillis()<deadline&&(!"Connected".equals(PushFollowRegistry.status(c))||registry.getLong("last_sync",0)<started))Thread.sleep(200);assertEquals("Fresh real server acknowledgement required","Connected",PushFollowRegistry.status(c));assertTrue(registry.getLong("last_sync",0)>=started);return;}
  if("observe".equals(stage)){String expected=InstrumentationRegistry.getArguments().getString("event","");assertFalse(expected.isEmpty());assertTrue("Actual FCM service must persist received event",Arrays.asList(p.getString("delivered","").split("\n")).contains(expected));try(FileWriter writer=new FileWriter(new File(c.getExternalFilesDir(null),"live-push-receipt.txt"))){writer.write("REAL_FCM_RECEIVED="+expected+"\n");}return;}
  assertFalse("Existing QA session must be cleaned up first",backup.exists());try(ObjectOutputStream out=new ObjectOutputStream(new FileOutputStream(backup))){out.writeObject(new HashMap<>(p.getAll()));}
  assertTrue(BuildConfig.FIREBASE_CONFIGURED);assertTrue(PushPreferences.available(c));
  p.edit().clear().putBoolean("enabled",true).putBoolean("daily",true).putBoolean("followed",true).putStringSet("shows",Collections.singleton("2188973988783817112")).commit();
  FirebaseMessaging.getInstance().setAutoInitEnabled(true);String token=Tasks.await(FirebaseMessaging.getInstance().getToken(),90,TimeUnit.SECONDS);assertNotNull(token);assertTrue(token.length()>20);try(FileWriter output=new FileWriter(new File(c.getExternalFilesDir(null),"qa-fcm-token.txt"))){output.write(token);} // Host pulls directly into private Firebase folder; never print.
 }
}
