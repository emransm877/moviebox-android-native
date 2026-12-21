package org.emransm.moviebox.phone;
import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import androidx.core.app.NotificationManagerCompat;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.util.*;
import static org.junit.Assert.*;
import static org.junit.Assume.*;
/** Actual Android33+ package grant/revoke policy. Does not claim visual permission-prompt testing. */
@RunWith(AndroidJUnit4.class)
public class PushPermissionScenarios {
 private String shell(String command)throws Exception{ParcelFileDescriptor fd=InstrumentationRegistry.getInstrumentation().getUiAutomation().executeShellCommand(command);try(InputStream in=new ParcelFileDescriptor.AutoCloseInputStream(fd);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[2048];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return out.toString("UTF-8");}}
 @Test public void realSystemPermissionGrantAndDenialGateDelivery()throws Exception{
  assumeTrue(Build.VERSION.SDK_INT>=33);String expected=InstrumentationRegistry.getArguments().getString("expectedPermission","");assumeTrue("Run host grant/revoke before starting instrumentation",expected.equals("granted")||expected.equals("denied"));Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();Map<String,?> saved=new HashMap<>(PushPreferences.preferences(c).getAll());
  try{PushPreferences.preferences(c).edit().clear().putBoolean("enabled",true).putBoolean("daily",true).commit();Map<String,String> d=new HashMap<>();d.put("type","daily");d.put("event_id","daily:2026-12-05");d.put("title","Owned permission QA");d.put("body","No notification is posted by this test.");d.put("link",PushPolicy.BASE);PushPolicy message=PushPolicy.parse(d);assertNotNull(message);boolean granted=expected.equals("granted");assertEquals(granted,PushPreferences.permission(c));assertEquals(granted,NotificationManagerCompat.from(c).areNotificationsEnabled());assertEquals(granted,PushPreferences.eligible(c,message));PushPreferences.preferences(c).edit().putBoolean("enabled",false).commit();assertFalse(PushPreferences.eligible(c,message));
  }finally{PushScenarios.restore(PushPreferences.preferences(c),saved);}
 }
}
