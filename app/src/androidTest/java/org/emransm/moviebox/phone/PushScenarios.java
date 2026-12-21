package org.emransm.moviebox.phone;
import android.app.NotificationManager;
import android.content.*;
import com.google.firebase.messaging.RemoteMessage;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import org.junit.runner.RunWith;
import java.util.*;
import static org.junit.Assert.*;
/** Owned data-only fixtures; these tests do not assert real FCM transport. */
@RunWith(AndroidJUnit4.class)
public class PushScenarios {
 private Context c; private Map<String,?> saved;
 @Before public void before(){c=InstrumentationRegistry.getInstrumentation().getTargetContext();saved=new HashMap<>(PushPreferences.preferences(c).getAll());PushPreferences.preferences(c).edit().clear().commit();}
 @After public void after(){restore(PushPreferences.preferences(c),saved);c.getSystemService(NotificationManager.class).cancel("daily:2026-12-05",0);}
 static void restore(SharedPreferences p,Map<String,?> values){SharedPreferences.Editor e=p.edit().clear();for(Map.Entry<String,?> v:values.entrySet()){Object x=v.getValue();if(x instanceof Boolean)e.putBoolean(v.getKey(),(Boolean)x);else if(x instanceof String)e.putString(v.getKey(),(String)x);else if(x instanceof Long)e.putLong(v.getKey(),(Long)x);else if(x instanceof Integer)e.putInt(v.getKey(),(Integer)x);else if(x instanceof Set)e.putStringSet(v.getKey(),new HashSet<>((Set<String>)x));}assertTrue(e.commit());}
 @Test public void defaultsRequireConsent(){assertFalse(PushPreferences.enabled(c));assertFalse(PushPreferences.preferences(c).getBoolean("daily",false));assertFalse(PushPreferences.preferences(c).getBoolean("followed",false));}
 @Test public void clickReceiptIsRequiredAndConsumed(){Intent i=new Intent(PushPreferences.ACTION).putExtra("push_type","daily").putExtra("push_event","daily:2026-12-05").putExtra("push_nonce","qa-once");assertEquals("",PushPreferences.navigation(c,i));PushPreferences.preferences(c).edit().putString("click:daily:2026-12-05","qa-once").commit();assertEquals("daily",PushPreferences.navigation(c,i));assertEquals("",PushPreferences.navigation(c,i));}
 @Test public void dataOnlyDeliveryHonoursOptOutAndDeduplicates()throws Exception{MovieBoxMessagingService service=new MovieBoxMessagingService();java.lang.reflect.Method attach=ContextWrapper.class.getDeclaredMethod("attachBaseContext",Context.class);attach.setAccessible(true);attach.invoke(service,c);Map<String,String> d=new HashMap<>();d.put("type","daily");d.put("event_id","daily:2026-12-05");d.put("title","Owned QA daily alert");d.put("body","Fixture delivery, not real FCM.");d.put("link",PushPolicy.BASE);RemoteMessage m=new RemoteMessage.Builder("owned-fixture").setData(d).build();service.onMessageReceived(m);assertFalse(PushPreferences.preferences(c).contains("delivered"));PushPreferences.preferences(c).edit().putBoolean("enabled",true).putBoolean("daily",true).commit();service.onMessageReceived(m);String history=PushPreferences.preferences(c).getString("delivered","");assertEquals("daily:2026-12-05",history);String nonce=PushPreferences.preferences(c).getString("click:daily:2026-12-05","");assertFalse(nonce.isEmpty());service.onMessageReceived(m);assertEquals(nonce,PushPreferences.preferences(c).getString("click:daily:2026-12-05",""));assertEquals(history,PushPreferences.preferences(c).getString("delivered",""));}
}
