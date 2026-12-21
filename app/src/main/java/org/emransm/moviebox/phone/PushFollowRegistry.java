package org.emransm.moviebox.phone;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Owner-operated followed-show registry. No FCM token, account or viewing history is uploaded. */
final class PushFollowRegistry {
 static volatile boolean pauseNetworkForOwnedTests;
 private static final ExecutorService WORK=new ThreadPoolExecutor(1,1,0,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(1),new ThreadPoolExecutor.DiscardOldestPolicy());
 private static final String STORE="moviebox-follow-registry-v1";
 private static SharedPreferences store(Context c){return c.getSharedPreferences(STORE,Context.MODE_PRIVATE);}
 static String status(Context context){SharedPreferences p=store(context);if(BuildConfig.PUSH_REGISTRY_URL.isEmpty())return "Connection not configured";return p.getBoolean("connected",false)&&desiredSignature(context).equals(p.getString("ack_signature",""))?"Connected":"Connection pending";}
 static void sync(Context context){
  if(pauseNetworkForOwnedTests||BuildConfig.PUSH_REGISTRY_URL.isEmpty())return;
  final Context app=context.getApplicationContext();SharedPreferences p=store(app);
  if(!p.contains("installation_id")&&!(PushPreferences.enabled(app)&&PushPreferences.permission(app)&&androidx.core.app.NotificationManagerCompat.from(app).areNotificationsEnabled()&&PushPreferences.available(app)))return;
  if(!desiredSignature(app).equals(p.getString("ack_signature","")))p.edit().putBoolean("connected",false).apply();
  long retry=p.getLong("retry_until",0);if(retry>System.currentTimeMillis())return;
  WORK.execute(()->attempt(app));
 }
 private static void attempt(Context context){
  SharedPreferences p=store(context);try{
   if(pauseNetworkForOwnedTests)return;
   String id=p.getString("installation_id",""),cap=p.getString("capability","");long expires=p.getLong("expires_at",0);
   if(!(PushPreferences.enabled(context)&&PushPreferences.available(context)&&PushPreferences.permission(context)&&androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled())&&expires<=System.currentTimeMillis()){p.edit().remove("installation_id").remove("capability").remove("expires_at").putBoolean("connected",false).apply();return;}
   if(!PushRegistryPolicy.id(id)){id=UUID.randomUUID().toString();cap="";expires=0;p.edit().putString("installation_id",id).remove("capability").remove("expires_at").apply();}
   if(!PushRegistryPolicy.capability(cap)||expires<System.currentTimeMillis()+24L*60*60*1000){
    if(expires>0&&expires<=System.currentTimeMillis()){id=UUID.randomUUID().toString();cap="";p.edit().putString("installation_id",id).remove("capability").apply();}
    JSONObject registration=request("POST","/v1/register",new JSONObject().put("installation_id",id),cap);
    cap=registration.optString("capability");expires=registration.optLong("expires_at");
    if(!PushRegistryPolicy.capability(cap)||expires<=System.currentTimeMillis()||expires>System.currentTimeMillis()+32L*24*60*60*1000)throw new IOException("Invalid registry response");
    p.edit().putString("capability",cap).putLong("expires_at",expires).apply();
   }
   SharedPreferences settings=PushPreferences.preferences(context);boolean enabled=PushPreferences.enabled(context)&&PushPreferences.available(context),permission=PushPreferences.permission(context)&&androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled();
   Set<String> ids=PushRegistryPolicy.subjects(enabled,permission,settings.getBoolean("followed",false),settings.getStringSet("shows",Collections.emptySet()));
   boolean daily=enabled&&permission&&settings.getBoolean("daily",false);
   String requestSignature=signature(ids,daily);
   JSONObject acknowledgement=request("PUT","/v1/follows",new JSONObject().put("installation_id",id).put("subject_ids",new JSONArray(ids)).put("daily_opt_in",daily),cap);
   JSONArray accepted=acknowledgement.optJSONArray("accepted_subject_ids");Set<String> confirmed=new HashSet<>();
   if(accepted==null||accepted.length()!=ids.size()||acknowledgement.optInt("followed",-1)!=ids.size())throw new IOException("Follow acknowledgement missing");
   for(int n=0;n<accepted.length();n++)if(!confirmed.add(accepted.getString(n)))throw new IOException("Duplicate follow acknowledgement");
   if(!ids.equals(confirmed))throw new IOException("Follow acknowledgement differs");
   boolean current=requestSignature.equals(desiredSignature(context));
   p.edit().putBoolean("connected",current).putString("ack_signature",requestSignature).putLong("last_sync",System.currentTimeMillis()).remove("retry_until").apply();if(!current)sync(context);
  }catch(RegistryFailure failed){
   SharedPreferences.Editor edit=p.edit().putBoolean("connected",false);
   if(failed.status==401)edit.remove("installation_id").remove("capability").remove("expires_at");
   edit.putLong("retry_until",System.currentTimeMillis()+(failed.status==429?Math.max(60000,Math.min(24L*60*60*1000,failed.retryMillis)):60000)).apply();
  }catch(Exception failed){p.edit().putBoolean("connected",false).putLong("retry_until",System.currentTimeMillis()+60000).apply();}
 }
 private static String signature(Set<String> ids,boolean daily){List<String> sorted=new ArrayList<>(ids);Collections.sort(sorted);StringBuilder value=new StringBuilder(Boolean.toString(daily)).append(":");for(String id:sorted)value.append(id).append(",");return value.toString();}
 private static String desiredSignature(Context context){SharedPreferences settings=PushPreferences.preferences(context);boolean active=PushPreferences.enabled(context)&&PushPreferences.available(context),permission=PushPreferences.permission(context)&&androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled();Set<String> ids=PushRegistryPolicy.subjects(active,permission,settings.getBoolean("followed",false),settings.getStringSet("shows",Collections.emptySet()));return signature(ids,active&&permission&&settings.getBoolean("daily",false));}
 private static JSONObject request(String method,String path,JSONObject body,String capability)throws Exception{
  HttpURLConnection connection=(HttpURLConnection)new URL(BuildConfig.PUSH_REGISTRY_URL+path).openConnection();
  connection.setConnectTimeout(8000);connection.setReadTimeout(8000);connection.setInstanceFollowRedirects(false);connection.setRequestMethod(method);connection.setRequestProperty("User-Agent","MovieBoxAndroid/"+BuildConfig.VERSION_NAME);connection.setRequestProperty("Content-Type","application/json; charset=utf-8");connection.setRequestProperty("Accept","application/json");
  if(!capability.isEmpty())connection.setRequestProperty("Authorization","Bearer "+capability);
  byte[] bytes=body.toString().getBytes(StandardCharsets.UTF_8);connection.setDoOutput(true);connection.setFixedLengthStreamingMode(bytes.length);
  try{try(OutputStream output=connection.getOutputStream()){output.write(bytes);}int status=connection.getResponseCode();if(status<200||status>=300){long retry=60000;try{retry=Long.parseLong(connection.getHeaderField("Retry-After"))*1000;}catch(Exception ignored){}throw new RegistryFailure(status,retry);}try(InputStream input=connection.getInputStream();ByteArrayOutputStream output=new ByteArrayOutputStream()){byte[] block=new byte[2048];int count;while((count=input.read(block))!=-1){if(output.size()+count>32768)throw new IOException("Registry response exceeds limit");output.write(block,0,count);}if(output.size()==0)return new JSONObject();return new JSONObject(Utf8Json.decode(output.toByteArray()));}}
  finally{connection.disconnect();}
 }
 private static final class RegistryFailure extends IOException{final int status;final long retryMillis;RegistryFailure(int status,long retry){super("Registry unavailable");this.status=status;retryMillis=retry;}}
}
