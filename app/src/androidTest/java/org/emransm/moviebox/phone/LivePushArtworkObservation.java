package org.emransm.moviebox.phone;
import android.app.NotificationManager;
import android.graphics.Bitmap;
import androidx.core.app.NotificationCompat;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import static org.junit.Assert.*;
import static org.junit.Assume.*;
/** Explicit real-CDN image and Android notification style observation; NOT a real FCM delivery test. */
@RunWith(AndroidJUnit4.class)
public class LivePushArtworkObservation {
 @Test public void realMatchedPanchayatImageAndNativeStyle()throws Exception{assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("liveArtwork","")));android.content.Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();assertTrue(android.os.Build.HARDWARE.contains("ranchu")||android.os.Build.HARDWARE.contains("goldfish"));Bitmap image=PushArtwork.load("https://pbcdn.aoneroom.com/image/2026/11/25/75af9aeab00117b7d628d9d765574f95.jpg");assertNotNull("Actual allowed CDN image must decode",image);assertTrue(Math.max(image.getWidth(),image.getHeight())<=1024);PushPreferences.channel(c);NotificationCompat.Builder builder=new NotificationCompat.Builder(c,PushPreferences.CHANNEL).setSmallIcon(R.drawable.ic_notification_moviebox).setContentTitle("Panchayat").setContentText("Season 5, Episode 1").setSubText("Notification preview");PushArtwork.apply(builder,image,false,"Season 5, Episode 1");c.getSystemService(NotificationManager.class).notify("owned-artwork-preview",0,builder.build());File folder=new File(c.getExternalFilesDir(null),"push-artwork-qa");assertTrue(folder.mkdirs()||folder.isDirectory());try(FileOutputStream output=new FileOutputStream(new File(folder,"matched-cover-decoded.png"))){assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,output));}}
}
