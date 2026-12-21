package org.emransm.moviebox.phone;

import android.net.Uri;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;
import static org.emransm.moviebox.phone.PhoneMediaScenarios.*;

@RunWith(AndroidJUnit4.class)
public class QualityRecoveryScenarios {
    static final class Feed extends Api {
        final AtomicInteger calls=new AtomicInteger();
        final java.util.concurrent.CountDownLatch entered=new java.util.concurrent.CountDownLatch(1);
        final java.util.concurrent.CountDownLatch resume=new java.util.concurrent.CountDownLatch(1);
        boolean hold;
        int status;
        boolean restricted;
        Feed()throws Exception{super("0123456789abcdef0123456789abcdef");}
        @Override public void warm(){}
        @Override public Object request(String path,Map<String,String> params,JSONObject body,boolean nativeApi)throws Exception{
            if(path.equals("/subject-api/play-related-rec"))return new JSONObject().put("items",new JSONArray());
            if(!path.equals("/subject-api/resource"))throw new java.io.IOException("Unrelated QA feed request");
            entered.countDown();
            if(hold&&!resume.await(5,java.util.concurrent.TimeUnit.SECONDS))throw new java.io.IOException("QA timeout");
            int n=calls.incrementAndGet();
            if(status!=0)throw new ServiceHttpException(status);
            JSONArray list=new JSONArray().put(row(480));
            if(n>1)list.put(row(1080)).put(row(720)).put(row(2160).put("resourceId","generated-fixture"));
            JSONArray advertised=new JSONArray();
            if(restricted)advertised.put(new JSONObject().put("resolution",2160).put("vipLocked",true)).put(new JSONObject().put("resolution",720).put("vipLocked",true))
                .put(new JSONObject().put("resolution",1080).put("requireMemberType",1));
            return new JSONObject().put("list",list).put("collectionResolutions",advertised);
        }
        JSONObject row(int quality)throws Exception{
            return new JSONObject().put("resolution",quality).put("resourceId","local-"+quality)
                .put("resourceLink","https://example.invalid/test-"+quality).put("duration",65);
        }
    }
    @After public void clearOwned()throws Exception{
        Library l=new Library(InstrumentationRegistry.getInstrumentation().getTargetContext());
        l.removeTitles("history",Collections.singleton("generated-native-phone-fixture"));l.close();
    }
    static void refresh(ActivityScenario<PhoneActivity> scenario,Feed feed)throws Exception{
        start(scenario,Uri.fromFile(fixture()).toString());waitFor(()->playing(scenario),15000);
        main(scenario,a->{
            ExoPlayer player=(ExoPlayer)field(a,"player");
            player.pause();player.seekTo(7000L);
            ((List<JSONObject>)field(a,"streams")).get(0).put("resolution",480);
            put(a,"api",feed);
            JSONObject audio=(JSONObject)field(a,"currentAudio");
            call(a,"refreshQualityMenu",new Class[]{JSONObject.class,int.class,int.class,ExoPlayer.class,int.class},audio,0,0,player,0);
            put(a,"currentAudio",new JSONObject(audio.toString()));
        });
    }
    static boolean pending(ActivityScenario<PhoneActivity> scenario){
        boolean[] result={false};main(scenario,a->result[0]=field(a,"pendingQualityRefresh")!=null);return result[0];
    }
    @Test public void scheduledRefreshAddsHdWithoutSwitchingOrSeeking()throws Exception{
        Feed feed=new Feed();
        try(ActivityScenario<PhoneActivity> scenario=ActivityScenario.launch(PhoneActivity.class)){
            refresh(scenario,feed);waitFor(()->pending(scenario),8000);
            ExoPlayer[] previous={null};main(scenario,a->previous[0]=(ExoPlayer)field(a,"player"));
            waitFor(()->{boolean[] ready={false};main(scenario,a->ready[0]=((List<?>)field(a,"streams")).size()==4);return ready[0];},56000);
            main(scenario,a->{
                assertSame(previous[0],field(a,"player"));assertFalse(previous[0].getPlayWhenReady());
                assertEquals(7000L,previous[0].getCurrentPosition(),250);
                List<JSONObject> rows=(List<JSONObject>)field(a,"streams");
                assertEquals(2160,rows.get(0).getInt("resolution"));assertEquals(1080,rows.get(1).getInt("resolution"));assertEquals(720,rows.get(2).getInt("resolution"));
                assertEquals(480,rows.get((Integer)field(a,"streamIndex")).getInt("resolution"));
            });
            assertEquals(2,feed.calls.get());assertFalse(pending(scenario));
        }
    }
    @Test public void leavingCancelsTimerAndAnotherEpisodeCannotRefresh()throws Exception{
        Feed feed=new Feed();feed.status=503;
        try(ActivityScenario<PhoneActivity> scenario=ActivityScenario.launch(PhoneActivity.class)){
            refresh(scenario,feed);waitFor(()->pending(scenario),8000);
            main(scenario,a->{
                Runnable job=(Runnable)field(a,"pendingQualityRefresh");
                call(a,"releasePlayer",new Class[]{});assertNull(field(a,"pendingQualityRefresh"));
                put(a,"episode",2);job.run();
            });
            assertEquals(1,feed.calls.get());
        }
    }
    @Test public void oldLookupCannotOverwriteSamePlayerRecovery()throws Exception{
        Feed feed=new Feed();feed.hold=true;feed.calls.incrementAndGet();
        try(ActivityScenario<PhoneActivity> scenario=ActivityScenario.launch(PhoneActivity.class)){
            refresh(scenario,feed);assertTrue(feed.entered.await(4,java.util.concurrent.TimeUnit.SECONDS));
            main(scenario,a->put(a,"recoveryRequest",(Integer)field(a,"recoveryRequest")+1));
            feed.resume.countDown();waitFor(()->feed.calls.get()==2,5000);
            Thread.sleep(400);InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            main(scenario,a->assertEquals(1,((List<?>)field(a,"streams")).size()));
            assertFalse(pending(scenario));
        }finally{feed.resume.countDown();}
    }
    @Test public void staleQualityTimerCannotReplaceFreshSources()throws Exception{
        Feed feed=new Feed();
        try(ActivityScenario<PhoneActivity> scenario=ActivityScenario.launch(PhoneActivity.class)){
            refresh(scenario,feed);waitFor(()->pending(scenario),8000);
            main(scenario,a->{
                Runnable job=(Runnable)field(a,"pendingQualityRefresh");
                call(a,"cancelQualityRefresh",new Class[]{});
                put(a,"recoveryRequest",(Integer)field(a,"recoveryRequest")+1);
                job.run();
            });
            Thread.sleep(400);
            assertEquals(1,feed.calls.get());assertFalse(pending(scenario));
        }
    }
    @Test public void explicitRestrictionBlocksAutoRetryAndHiddenRows()throws Exception{
        Feed feed=new Feed();feed.restricted=true;feed.calls.incrementAndGet();
        List<JSONObject> rows=feed.playback(movie(),0,0);
        assertEquals(1,rows.size());assertEquals(480,rows.get(0).getInt("resolution"));
        assertFalse(((Api.QualityOptions)rows).canRefresh);
        assertEquals(2,feed.calls.get());
    }
}
