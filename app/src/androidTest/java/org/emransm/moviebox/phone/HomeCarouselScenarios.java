package org.emransm.moviebox.phone;
import android.net.Uri;import android.view.*;import androidx.recyclerview.widget.*;import androidx.test.core.app.ActivityScenario;import androidx.test.ext.junit.runners.AndroidJUnit4;import org.json.*;import org.junit.Test;import org.junit.runner.RunWith;import java.util.*;import static org.junit.Assert.*;import static org.emransm.moviebox.phone.PhoneMediaScenarios.*;
@RunWith(AndroidJUnit4.class) public class HomeCarouselScenarios {
 static class Feed extends BlockFlowScenarios.FakeApi {final Set<String> checked=Collections.synchronizedSet(new HashSet<>());final String local;String selected="";Feed()throws Exception{local=Uri.fromFile(fixture()).toString();}public List<JSONObject> home()throws Exception{List<JSONObject> all=new ArrayList<>();for(int n=0;n<100;n++)all.add(new JSONObject().put("subjectId","qa-carousel-"+n).put("title","Owned carousel "+n).put("subjectType",1).put("releaseDate",new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date(System.currentTimeMillis()-86400000L))).put("countryName","United States").put("imdbRatingCount",2100).put("cover",new JSONObject().put("url","https://original-demo.invalid/poster-"+(n%6)+".png").put("width",480).put("height",720)).put("banner",new JSONObject().put("url","https://original-demo.invalid/banner.png").put("width",960).put("height",540)));return all;}public JSONObject detail(JSONObject item)throws Exception{return new JSONObject(item.toString());}public List<JSONObject> initialPlayback(JSONObject item,int season,int episode,int quality)throws Exception{selected=item.getString("subjectId");return Collections.singletonList(new JSONObject().put("resourceId","owned-carousel-media").put("resourceLink",checked.add(item.getString("subjectId"))?"https://owned.invalid/movie.mp4":local).put("duration",1800).put("size",50000000).put("resolution",720));}public List<JSONObject> playback(JSONObject item,int season,int episode)throws Exception{return initialPlayback(item,season,episode,720);}public List<JSONObject> captions(JSONObject item,JSONObject stream){return Collections.emptyList();}}
 static void resetFeatures(ActivityScenario<PhoneActivity> scenario){
  main(scenario,a->{put(a,"spotlightRetryAt",0L);((Set<?>)field(a,"failedFeatured")).clear();((Set<?>)field(a,"offeredFeatured")).clear();});
 }
 static void isolateHome(ActivityScenario<PhoneActivity> scenario,Feed feed)throws Exception{
  BlockFlowScenarios.isolate(scenario,feed);resetFeatures(scenario);android.graphics.BitmapFactory.Options options=new android.graphics.BitmapFactory.Options();options.inPreferredConfig=android.graphics.Bitmap.Config.RGB_565;
  android.graphics.Bitmap[] posters=new android.graphics.Bitmap[6];for(int i=0;i<6;i++)posters[i]=android.graphics.Bitmap.createScaledBitmap(android.graphics.BitmapFactory.decodeFile(OwnedQaArtwork.copy("release-poster-"+i+".png").toString(),options),240,360,true);
  android.graphics.Bitmap banner=android.graphics.Bitmap.createScaledBitmap(android.graphics.BitmapFactory.decodeFile(OwnedQaArtwork.copy("release-banner.png").toString(),options),768,432,true);
  main(scenario,a->{android.util.LruCache<String,android.graphics.Bitmap> cache=(android.util.LruCache<String,android.graphics.Bitmap>)field(a,"bitmapCache");for(int i=0;i<6;i++)for(int width:new int[]{160,360})cache.put("https://original-demo.invalid/poster-"+i+".png@"+width,posters[i]);for(int width:new int[]{640,960,1280})cache.put("https://original-demo.invalid/banner.png@"+width,banner);});
 }
 static RecyclerView recycler(View root){if(root instanceof RecyclerView)return (RecyclerView)root;if(root instanceof ViewGroup)for(int n=0;n<((ViewGroup)root).getChildCount();n++){RecyclerView found=recycler(((ViewGroup)root).getChildAt(n));if(found!=null)return found;}return null;}
 static int first(ActivityScenario<PhoneActivity> s){int[] value={-1};main(s,a->{RecyclerView r=recycler((View)field(a,"root"));if(r!=null)value[0]=((LinearLayoutManager)r.getLayoutManager()).findFirstVisibleItemPosition();});return value[0];}
 static String diagnostic(ActivityScenario<PhoneActivity> scenario,RecyclerView expected){String[] report={""};main(scenario,a->{View root=(View)field(a,"root");RecyclerView actual=recycler(root);StringBuilder out=new StringBuilder("route=").append(field(a,"route")).append(" generation=").append(field(a,"generation")).append(" expectedRecycler=").append(System.identityHashCode(expected)).append(" actualRecycler=").append(System.identityHashCode(actual)).append(" same=").append(expected==actual);
  if(actual!=null){LinearLayoutManager layout=(LinearLayoutManager)actual.getLayoutManager();out.append(" attached=").append(actual.isAttachedToWindow()).append(" count=").append(actual.getAdapter().getItemCount()).append(" first=").append(layout.findFirstVisibleItemPosition()).append(" last=").append(layout.findLastVisibleItemPosition()).append(" scrollState=").append(actual.getScrollState()).append(" size=").append(actual.getWidth()).append('x').append(actual.getHeight()).append(" childPositions=");for(int i=0;i<actual.getChildCount();i++){View child=actual.getChildAt(i);out.append(actual.getChildAdapterPosition(child)).append('@').append(child.getLeft()).append(':').append(child.getRight()).append(" desc=").append(child.getContentDescription()).append(';');}}
  out.append(" rootDescriptions=");appendDescriptions(root,out);report[0]=out.toString();});return report[0];}
 static void appendDescriptions(View view,StringBuilder out){if(out.length()>14000)return;CharSequence description=view.getContentDescription();if(description!=null)out.append('[').append(view.getClass().getSimpleName()).append(":").append(description).append(" shown=").append(view.isShown()).append(']');if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++)appendDescriptions(((ViewGroup)view).getChildAt(i),out);}
 @Test public void hundredCandidatesAreBoundedAndLastPlayUsesItsOwnTitle()throws Exception{
  Feed feed=new Feed();try(ActivityScenario<PhoneActivity>s=ActivityScenario.launch(PhoneActivity.class)){
   isolateHome(s,feed);main(s,a->call(a,"browse",new Class[]{String.class},"Discover"));
   waitFor(()->{boolean[] full={false};main(s,a->{RecyclerView r=recycler((View)field(a,"root"));full[0]=r!=null&&r.getAdapter().getItemCount()==8;});return full[0];},6000);
   main(s,a->{RecyclerView r=recycler((View)field(a,"root"));assertTrue("Recycle visible cards",r.getChildCount()<=6);((LinearLayoutManager)r.getLayoutManager()).scrollToPositionWithOffset(7,0);});
   String[] label={null};waitFor(()->{main(s,a->{RecyclerView r=recycler((View)field(a,"root"));RecyclerView.ViewHolder last=r.findViewHolderForAdapterPosition(7);if(last!=null)label[0]=last.itemView.getContentDescription().toString().substring("Play featured title, ".length());});return label[0]!=null;},5000);
   feed.selected="";BlockFlowScenarios.clickRoot(s,"Play "+label[0]);waitFor(()->playing(s),15000);assertEquals(label[0].replace("Owned carousel ","qa-carousel-"),feed.selected);
  }
 }
 @Test public void recentPopularReleasedOnlyAndNoDuplicateEditions()throws Exception{
  List<JSONObject> rows=new Feed().home();JSONObject us=rows.get(0);
  JSONObject india=rows.get(1).put("countryName","India").put("originalLanguage","hi").put("subjectType",2);
  rows.get(2).put("countryName","India").put("originalLanguage","ta");
  rows.get(3).put("countryName","Canada");rows.get(4).put("hasResource",false);rows.get(5).put("vipLocked",true);
  rows.get(6).put("releaseDate","2000-01-01");rows.get(7).put("releaseDate","2099-01-01");
  rows.get(8).put("title","Film [CAM]");rows.get(9).put("title",us.getString("title")+" [Hindi]");
  rows.get(10).put("imdbRatingCount",10);rows.get(11).put("isTrailer",true);rows.get(12).put("title","Unknown");
  List<JSONObject> result=HomeSpotlight.picks(rows.subList(0,13),Collections.emptySet(),System.currentTimeMillis(),new Random(1));
  assertEquals(2,result.size());assertTrue(result.contains(us));assertTrue(result.contains(india));
  assertEquals(12,HomeSpotlight.picks(rows,Collections.emptySet(),System.currentTimeMillis(),new Random(3)).size());
  assertEquals(Collections.singletonList(india),HomeSpotlight.picks(rows.subList(0,2),Collections.singleton(us.getString("subjectId")),System.currentTimeMillis(),new Random(4)));
 }
 @Test public void onlyPlayableEntriesAndExactSavedEpisode()throws Exception{
  SliderPlaybackScenarios.Local service=new SliderPlaybackScenarios.Local(){
   @Override public List<JSONObject> initialPlayback(JSONObject item,int season,int episode,int quality)throws Exception{
    List<JSONObject> rows=super.initialPlayback(item,season,episode,quality);
    rows.get(0).put("resourceLink","https://owned.invalid/episode.mp4").put("duration",1800).put("size",50000000);
    return rows;
   }
  };
  JSONObject title=new Feed().home().get(1).put("subjectType",2);
  JSONObject saved=new JSONObject().put("item",new JSONObject().put("subject",title).put("season",2).put("episode",4).put("position",12345).put("updated",22));
  assertNotNull(HomeSpotlight.verified(service,title,saved,720));assertEquals(2,service.se);assertEquals(4,service.ep);
  JSONObject movie=new Feed().home().get(0);
  Feed invalid=new Feed(){public List<JSONObject> initialPlayback(JSONObject item,int s,int e,int q)throws Exception{return Arrays.asList(new JSONObject().put("resourceLink",""),new JSONObject().put("resourceLink","https://sample.invalid/").put("vipLocked",true));}};
  assertNull(HomeSpotlight.verified(invalid,movie,saved,720));
  Feed mixed=new Feed(){
   public List<JSONObject> initialPlayback(JSONObject item,int s,int e,int q)throws Exception{
    JSONObject clean=new JSONObject().put("resolution",480).put("resourceLink","https://owned.invalid/movie.mp4").put("duration",1800).put("size",50000000);
    return Arrays.asList(new JSONObject(clean.toString()).put("resolution",1080).put("qualityTag","HD-CAM"),clean);
   }
  };
  assertNull(HomeSpotlight.verified(mixed,movie,saved,720));
 }
 @Test public void sparseBannersRequireMatchingDetailBeforeOffer()throws Exception{
  int[] calls={0,0};
  Feed service=new Feed(){
   public JSONObject detail(JSONObject item)throws Exception{
    calls[0]++;
    JSONObject result=new JSONObject(item.toString());
    if(calls[0]==1)return result;
    return result.put("countryName",calls[0]==2?"UK":"United States").put("imdbRatingValue","7.2");
   }
   public List<JSONObject> initialPlayback(JSONObject item,int season,int episode,int quality)throws Exception{
    calls[1]++;return super.initialPlayback(item,season,episode,quality);
   }
  };
  List<JSONObject> rows=service.home();
  for(JSONObject row:rows){row.remove("countryName");row.remove("imdbRatingCount");}
  List<JSONObject> pool=HomeSpotlight.picks(rows,Collections.emptySet(),System.currentTimeMillis(),new Random(1));
  assertEquals(12,pool.size());
  assertNull(HomeSpotlight.verified(service,pool.get(0),new JSONObject(),720));
  assertNull(HomeSpotlight.verified(service,pool.get(1),new JSONObject(),720));
  assertEquals(0,calls[1]);
  JSONObject enriched=HomeSpotlight.verified(service,pool.get(2),new JSONObject(),720);
  assertNotNull(enriched);assertEquals("United States",enriched.getString("countryName"));
  assertFalse(pool.get(2).has("countryName"));assertEquals(3,calls[0]);assertEquals(1,calls[1]);
 }
 @Test public void featuredRejectsCamClipsAndInvalidLinks()throws Exception{
  JSONObject src=new JSONObject().put("resolution",480).put("resourceLink","https://media.invalid/movie.m3u8");
  assertTrue(HomeSpotlight.offer(src));
  assertTrue(HomeSpotlight.offer(src.put("size",50000000).put("duration",1800)));
  for(String marker:new String[]{"HD-CAM","HDTS","Trailer","CAMRip","preview"})
   assertFalse(HomeSpotlight.offer(new JSONObject(src.toString()).put("qualityTag",marker)));
  assertFalse(HomeSpotlight.offer(new JSONObject(src.toString()).put("duration",15)));
  assertFalse(HomeSpotlight.offer(new JSONObject(src.toString()).put("size",1024)));
  assertFalse(HomeSpotlight.offer(new JSONObject(src.toString()).put("isCam",true)));
  for(String link:new String[]{"https://","https://host.invalid/","http://host.invalid/movie","https://user@host.invalid/movie","https://host.invalid/film.CAM.mp4"})
   assertFalse(HomeSpotlight.offer(new JSONObject(src.toString()).put("resourceLink",link)));
  JSONObject show=new Feed().home().get(0).put("subjectType",2).put("latestSeasonDate","2099-01-01");
  assertTrue(HomeSpotlight.picks(Collections.singletonList(show),Collections.emptySet(),System.currentTimeMillis(),new Random(1)).isEmpty());
 }
 @Test public void rejectedSlidesDoNotHideSearchOrNormalRails()throws Exception{
  Set<String> rejected=Collections.synchronizedSet(new HashSet<>());
  Feed feed=new Feed(){public List<JSONObject> initialPlayback(JSONObject item,int s,int e,int q)throws Exception{rejected.add(item.getString("subjectId"));throw new Api.NoSourcesException();}};
  try(ActivityScenario<PhoneActivity>s=ActivityScenario.launch(PhoneActivity.class)){
   isolateHome(s,feed);main(s,a->call(a,"browse",new Class[]{String.class},"Discover"));
   waitFor(()->{boolean[] all={false};main(s,a->all[0]=((Set<?>)field(a,"failedFeatured")).size()==12);return all[0];},12000);
   assertEquals(12,rejected.size());
   main(s,a->{View root=(View)field(a,"root");assertNull(descriptionPrefix(root,"Play featured artwork, "));assertNotNull(description(root,"Search catalogue"));assertNotNull(homeLabel(root,"New Movies"));assertEquals(0,recycler(root).getAdapter().getItemCount());});
  }
 }
 @Test public void homeHasNoPauseControlAndStillAutoAdvances()throws Exception{Feed feed=new Feed();try(ActivityScenario<PhoneActivity>s=ActivityScenario.launch(PhoneActivity.class)){isolateHome(s,feed);main(s,a->call(a,"browse",new Class[]{String.class},"Discover"));waitFor(()->first(s)>=0,5000);main(s,a->{View root=(View)field(a,"root");assertNull(description(root,"Pause featured carousel"));assertNull(description(root,"Play featured carousel"));assertNull(description(root,"Pause or resume featured rotation"));});int before=first(s);waitFor(()->first(s)>before,9500);}}
 static View descriptionPrefix(View root,String prefix){CharSequence label=root.getContentDescription();if(label!=null&&label.toString().startsWith(prefix))return root;if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++){View found=descriptionPrefix(((ViewGroup)root).getChildAt(i),prefix);if(found!=null)return found;}return null;}
 @Test public void searchAndTabsOverlayTallFeaturedArtwork()throws Exception{
  Feed feed=new Feed();try(ActivityScenario<PhoneActivity>s=ActivityScenario.launch(PhoneActivity.class)){
   isolateHome(s,feed);main(s,a->call(a,"browse",new Class[]{String.class},"Discover"));
   waitFor(()->{boolean[] ready={false};main(s,a->{View root=(View)field(a,"root");View art=descriptionPrefix(root,"Play featured artwork, ");RecyclerView cards=recycler(root);ready[0]=art!=null&&art.getHeight()>0&&cards!=null&&((LinearLayoutManager)cards.getLayoutManager()).findFirstVisibleItemPosition()>=0;});return ready[0];},5000);
   BlockFlowScenarios.capture("qa-home-layered-artwork.png");
   main(s,a->{View root=(View)field(a,"root");View chrome=(View)field(a,"homeChrome");View art=descriptionPrefix(root,"Play featured artwork, ");RecyclerView cards=recycler(root);
    assertNotNull("Home chrome must exist",chrome);assertNotNull("Current featured artwork must exist",art);assertNotNull("Featured preview list must exist",cards);
    int[] top=new int[2];art.getLocationInWindow(top);assertEquals("Art reaches window top",0,top[1]);assertTrue("Search clears status area",chrome.getPaddingTop()>0);
    assertSame("Search/tabs and artwork must share the hero",art.getParent(),chrome.getParent());assertSame("Preview cards remain within the artwork composition",art.getParent(),cards.getParent());float density=a.getResources().getDisplayMetrics().density;
    assertTrue("Featured artwork must exceed the old164dp strip; actual="+art.getHeight()/density,art.getHeight()/density>=280);assertTrue("Header is above the art rather than consuming a separate row",chrome.getTop()<art.getBottom());assertTrue("Preview cards clear the header; cardsTop="+cards.getTop()+" chromeBottom="+chrome.getBottom(),cards.getTop()>=chrome.getBottom());
    assertNotNull("Search action stays available",description(root,"Search catalogue"));assertNull("Home carousel has no visible pause control",descriptionPrefix(root,"Pause featured carousel"));
   });
  }
 }

 static android.widget.TextView homeLabel(View root,String value){if(root instanceof android.widget.TextView&&value.contentEquals(((android.widget.TextView)root).getText()))return (android.widget.TextView)root;if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++){android.widget.TextView found=homeLabel(((ViewGroup)root).getChildAt(i),value);if(found!=null)return found;}return null;}
 @Test public void homeCategoriesUseBalancedSpacingAndRailAlignment()throws Exception{
  try(ActivityScenario<PhoneActivity>s=ActivityScenario.launch(PhoneActivity.class)){
   BlockFlowScenarios.isolate(s,new Feed());main(s,a->call(a,"browse",new Class[]{String.class},"Discover"));waitFor(()->first(s)>=0,5000);
   main(s,a->{View root=(View)field(a,"root");android.widget.TextView heading=(android.widget.TextView)root.findViewWithTag("home-category-heading");View chips=root.findViewWithTag("home-category-chips");android.widget.TextView movies=homeLabel(root,"New Movies");assertNotNull(heading);assertNotNull(chips);assertNotNull(movies);float density=a.getResources().getDisplayMetrics().density;int[] labelAt=new int[2],chipsAt=new int[2],moviesAt=new int[2];heading.getLocationInWindow(labelAt);chips.getLocationInWindow(chipsAt);movies.getLocationInWindow(moviesAt);assertEquals("Categories starts at the card gutter",chipsAt[0],labelAt[0]);assertEquals("Home section labels share the same left gutter",moviesAt[0],labelAt[0]);assertEquals("Explicit breathing room above category cards",8*density,chips.getTop()-heading.getBottom(),1f);assertEquals("Category navigation label remains restrained",16f,heading.getTextSize()/a.getResources().getDisplayMetrics().scaledDensity,.1f);assertTrue("Heading has enough height for scaled text",heading.getHeight()>=heading.getLineHeight());assertEquals("Label uses medium rather than bold style",android.graphics.Typeface.NORMAL,heading.getTypeface().getStyle());});
   BlockFlowScenarios.capture("qa-home-categories-alignment.png");
  }
 }

}
