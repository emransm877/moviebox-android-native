package org.emransm.moviebox.phone;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import javax.net.ssl.HttpsURLConnection;
import java.net.URL;
import java.io.InputStream;
import androidx.core.app.NotificationCompat;
/** Bounded optional image fetch. Failure leaves a usable text notification. */
final class PushArtwork {
 interface Connection { HttpsURLConnection open(URL url)throws java.io.IOException; }
 static Bitmap load(String location){return load(location,url->(HttpsURLConnection)url.openConnection());}
 static Bitmap load(String location,Connection opener){if(!PushArtworkPolicy.safe(location))return null;HttpsURLConnection connection=null;long deadline=System.currentTimeMillis()+5000;try{connection=opener.open(new URL(location));connection.setConnectTimeout(2000);connection.setReadTimeout(3000);connection.setInstanceFollowRedirects(false);connection.setRequestProperty("Accept","image/jpeg,image/png,image/webp,image/gif");if(connection.getResponseCode()!=200||!PushArtworkPolicy.imageMime(connection.getContentType())||connection.getContentLength()>PushArtworkPolicy.MAX_BYTES)return null;byte[] bytes;try(InputStream input=connection.getInputStream()){bytes=PushArtworkPolicy.bounded(input,deadline);}return decode(bytes);}catch(Exception|OutOfMemoryError unavailable){return null;}finally{if(connection!=null)connection.disconnect();}}
 static Bitmap decode(byte[] bytes){if(bytes==null||bytes.length==0||bytes.length>PushArtworkPolicy.MAX_BYTES)return null;try{BitmapFactory.Options size=new BitmapFactory.Options();size.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,size);if(size.outWidth<=0||size.outHeight<=0||size.outWidth>8192||size.outHeight>8192)return null;BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=1;while(Math.max(size.outWidth,size.outHeight)/options.inSampleSize>1024)options.inSampleSize*=2;options.inPreferredConfig=Bitmap.Config.ARGB_8888;return BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);}catch(RuntimeException|OutOfMemoryError invalid){return null;}}
 static Bitmap logo(Context c){try{Bitmap result=Bitmap.createBitmap(128,128,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(result);Drawable icon=AppLogos.drawable(c);icon.setBounds(12,12,116,116);icon.draw(canvas);return result;}catch(RuntimeException|OutOfMemoryError unavailable){return null;}}
 static void apply(NotificationCompat.Builder builder,Bitmap image,boolean release,String body){if(image==null)return;float scale=Math.min(1f,128f/Math.max(image.getWidth(),image.getHeight()));builder.setLargeIcon(Bitmap.createScaledBitmap(image,Math.max(1,Math.round(image.getWidth()*scale)),Math.max(1,Math.round(image.getHeight()*scale)),true));if(!release)builder.setStyle(new NotificationCompat.BigPictureStyle().bigPicture(image).bigLargeIcon((Bitmap)null).setSummaryText(body));}
}
