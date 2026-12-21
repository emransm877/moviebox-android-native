package org.emransm.moviebox.phone;
import android.graphics.*;
import androidx.core.app.NotificationCompat;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import javax.net.ssl.*;
import java.net.URL;
import java.security.cert.Certificate;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class PushArtworkScenarios {
 private byte[] png(int w,int h)throws Exception{Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);b.eraseColor(0xff45c8ab);ByteArrayOutputStream output=new ByteArrayOutputStream();b.compress(Bitmap.CompressFormat.PNG,100,output);b.recycle();return output.toByteArray();}
 @Test public void actualDecodeDownsamplesAndBrokenImagesFallBack()throws Exception{Bitmap image=PushArtwork.decode(png(2100,1400));assertNotNull(image);assertTrue(Math.max(image.getWidth(),image.getHeight())<=1024);assertNull(PushArtwork.decode(new byte[]{1,2,3}));assertNull(PushArtwork.decode(new byte[PushArtworkPolicy.MAX_BYTES+1]));assertNull(PushArtwork.decode(png(8193,1)));}
 @Test public void networkPolicyRejectsRedirectMimeAndOversizeWithoutReadingBody()throws Exception{for(int test=0;test<3;test++){final int mode=test;final boolean[] read={false};assertNull(PushArtwork.load("https://pbcdn.aoneroom.com/image/owned.png",url->new Fake(url,mode,read)));assertFalse(read[0]);}assertNull(PushArtwork.load("https://evil.invalid/image/x",url->{throw new AssertionError("Unsafe host must never open");}));}
 @Test public void nativeStyleHasThumbnailAndExpandedImageButMissingArtUsesText()throws Exception{android.content.Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();NotificationCompat.Builder text=new NotificationCompat.Builder(c,PushPreferences.CHANNEL).setSmallIcon(R.drawable.ic_notification_moviebox).setContentTitle("Owned QA").setContentText("Text fallback");PushArtwork.apply(text,null,false,"Text fallback");assertNull(text.build().getLargeIcon());Bitmap image=PushArtwork.decode(png(800,1200));NotificationCompat.Builder rich=new NotificationCompat.Builder(c,PushPreferences.CHANNEL).setSmallIcon(R.drawable.ic_notification_moviebox).setContentTitle("Owned QA");PushArtwork.apply(rich,image,false,"Expanded artwork");android.app.Notification built=rich.build();assertNotNull(built.getLargeIcon());assertNotNull(built.extras.getParcelable("android.picture"));assertNotNull(PushArtwork.logo(c));}
 static final class Fake extends HttpsURLConnection{int mode;boolean[] read;Fake(URL u,int m,boolean[] r){super(u);mode=m;read=r;}public int getResponseCode(){assertFalse(getInstanceFollowRedirects());assertEquals(2000,getConnectTimeout());assertEquals(3000,getReadTimeout());assertNull(getRequestProperty("Authorization"));assertNull(getRequestProperty("Cookie"));return mode==0?302:200;}public String getContentType(){return mode==1?"text/html":"image/png";}public int getContentLength(){return mode==2?PushArtworkPolicy.MAX_BYTES+1:-1;}public InputStream getInputStream(){read[0]=true;return new ByteArrayInputStream(new byte[0]);}public void disconnect(){}public boolean usingProxy(){return false;}public void connect(){}public String getCipherSuite(){return "";}public Certificate[] getLocalCertificates(){return null;}public Certificate[] getServerCertificates(){return null;}}
}
