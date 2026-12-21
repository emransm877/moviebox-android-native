package org.emransm.moviebox.phone;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static org.emransm.moviebox.phone.PhoneMediaScenarios.*;
@RunWith(AndroidJUnit4.class)
public class TitleLinkScenarios {
 static class Service extends SliderPlaybackScenarios.Local {
  Service()throws Exception{}
  @Override public JSONObject detail(JSONObject item)throws Exception{return new JSONObject(item.toString()).put("title","Owned linked series").put("subjectType",2).put("seasons",new JSONArray().put(new JSONObject().put("se",1).put("allEp","1,2")).put(new JSONObject().put("se",5).put("allEp","1,2,3")));}
 }
 private static Intent link(String query){return new Intent(Intent.ACTION_VIEW,Uri.parse("moviebox://watch?subjectId=9001"+query));}
 @Test public void warmLinkOverridesOtherSeasonHistoryAndSupportsRepeatedSelection()throws Exception{
  Service service=new Service();try(ActivityScenario<PhoneActivity> s=ActivityScenario.launch(PhoneActivity.class)){
   BlockFlowScenarios.isolate(s,service);Intent[] launch={null};main(s,a->{launch[0]=a.getIntent();((Library)field(a,"library")).progress(new JSONObject().put("subjectId","9001").put("subjectType",2).put("title","Owned linked series"),1,2,10000,65000,false);call(a,"onNewIntent",new Class[]{Intent.class},link("&season=5&episode=1"));});
   waitFor(()->playing(s),12000);assertEquals(5,service.se);assertEquals(1,service.ep);
   main(s,a->call(a,"onNewIntent",new Class[]{Intent.class},link("&season=5&episode=3")));waitFor(()->playing(s)&&service.ep==3,12000);assertEquals(5,service.se);main(s,a->a.setIntent(launch[0]));
  }
 }
 @Test public void unavailableSeasonDoesNotStartWrongEpisode()throws Exception{
  Service service=new Service();try(ActivityScenario<PhoneActivity> s=ActivityScenario.launch(PhoneActivity.class)){
   BlockFlowScenarios.isolate(s,service);main(s,a->call(a,"handleTitleIntent",new Class[]{Intent.class},link("&season=9&episode=1")));
   waitFor(()->{boolean[] done={false};main(s,a->done[0]=((TextView)field(a,"status")).getText().toString().contains("not available"));return done[0];},6000);
   main(s,a->assertNull(field(a,"player")));assertEquals("",service.id);
  }
 }
 @Test public void malformedLinkKeepsExistingPlayer()throws Exception{
  Service service=new Service();try(ActivityScenario<PhoneActivity> s=ActivityScenario.launch(PhoneActivity.class)){
   BlockFlowScenarios.isolate(s,service);main(s,a->call(a,"handleTitleIntent",new Class[]{Intent.class},link("&season=5&episode=1")));waitFor(()->playing(s),12000);
   Object[] original={null};main(s,a->{Intent launch=a.getIntent();original[0]=field(a,"player");call(a,"onNewIntent",new Class[]{Intent.class},link("&season=5&season=1"));assertSame(original[0],field(a,"player"));a.setIntent(launch);});
  }
 }
 @Test public void failedFirstDetailRetryRetainsExactSeason()throws Exception{
  Service service=new Service(){int attempts;@Override public JSONObject detail(JSONObject item)throws Exception{if(attempts++==0)throw new java.io.IOException("Owned initial link detail failure");return super.detail(item);}};
  try(ActivityScenario<PhoneActivity> s=ActivityScenario.launch(PhoneActivity.class)){
   BlockFlowScenarios.isolate(s,service);main(s,a->call(a,"handleTitleIntent",new Class[]{Intent.class},link("&season=5&episode=1")));
   waitFor(()->{boolean[] ready={false};main(s,a->ready[0]=description((View)field(a,"root"),"Retry video loading")!=null);return ready[0];},6000);
   main(s,a->assertTrue(description((View)field(a,"root"),"Retry video loading").performClick()));waitFor(()->playing(s),12000);assertEquals(5,service.se);assertEquals(1,service.ep);
  }
 }
 @Test public void externalWarmIntentReusesActivityAndOpensRequestedEpisode()throws Exception{
  Service service=new Service();try(ActivityScenario<PhoneActivity> s=ActivityScenario.launch(PhoneActivity.class)){
   BlockFlowScenarios.isolate(s,service);Intent[] launch={null};main(s,a->{launch[0]=a.getIntent();call(a,"handleTitleIntent",new Class[]{Intent.class},link("&season=5&episode=1"));});waitFor(()->playing(s),12000);
   android.content.Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();context.startActivity(link("&season=5&episode=3").setPackage(context.getPackageName()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   waitFor(()->playing(s)&&service.ep==3,12000);main(s,a->{assertTrue(a.getIntent().getDataString().endsWith("episode=3"));assertEquals(5,service.se);a.setIntent(launch[0]);});
  }
 }
 @Test public void packagedManifestResolvesPublicCustomLink(){
  android.content.Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();Intent intent=link("&season=5&episode=1").addCategory(Intent.CATEGORY_BROWSABLE).setPackage(context.getPackageName());
  android.content.pm.ResolveInfo resolved=context.getPackageManager().resolveActivity(intent,android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);assertNotNull(resolved);assertTrue(resolved.activityInfo.name.endsWith("PhoneActivity"));
 }
}
