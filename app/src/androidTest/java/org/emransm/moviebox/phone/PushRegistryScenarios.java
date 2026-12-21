package org.emransm.moviebox.phone;
import android.content.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.*;
import static org.junit.Assert.*;
import static org.junit.Assume.*;
/** Local acknowledgement semantics; this fixture never claims a server request. */
@RunWith(AndroidJUnit4.class)
public class PushRegistryScenarios {
 @Test public void staleAcknowledgementCannotClaimNewFollowsConnected()throws Exception{Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();assumeTrue(!BuildConfig.PUSH_REGISTRY_URL.isEmpty()&&PushPreferences.available(c)&&PushPreferences.permission(c)&&androidx.core.app.NotificationManagerCompat.from(c).areNotificationsEnabled());SharedPreferences registry=c.getSharedPreferences("moviebox-follow-registry-v1",0),push=PushPreferences.preferences(c);Map<String,?> beforeRegistry=new HashMap<>(registry.getAll()),beforePush=new HashMap<>(push.getAll());try{java.lang.reflect.Method signature=PushFollowRegistry.class.getDeclaredMethod("desiredSignature",Context.class);signature.setAccessible(true);push.edit().clear().putBoolean("enabled",true).putBoolean("followed",true).putStringSet("shows",Collections.singleton("2188973988783817112")).commit();registry.edit().putBoolean("connected",true).putString("ack_signature",(String)signature.invoke(null,c)).commit();assertEquals("Connected",PushFollowRegistry.status(c));push.edit().putStringSet("shows",Collections.singleton("3455484483804217816")).commit();assertEquals("Connection pending",PushFollowRegistry.status(c));registry.edit().putString("ack_signature",(String)signature.invoke(null,c)).commit();assertEquals("Connected",PushFollowRegistry.status(c));push.edit().putBoolean("daily",true).commit();assertEquals("Connection pending",PushFollowRegistry.status(c));}finally{PushScenarios.restore(registry,beforeRegistry);PushScenarios.restore(push,beforePush);}}
}
