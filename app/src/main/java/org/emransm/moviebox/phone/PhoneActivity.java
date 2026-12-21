package org.emransm.moviebox.phone;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import android.text.*;
import android.util.LruCache;
import androidx.recyclerview.widget.*;
import androidx.media3.common.*;
import androidx.media3.exoplayer.*;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;
import androidx.media3.session.MediaSession;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** Independently authored touch client. Native Android views and native Media3 playback. */
@androidx.media3.common.util.UnstableApi
public class PhoneActivity extends Activity {
    private final Handler ui=new Handler(Looper.getMainLooper());private final long createdAt=SystemClock.elapsedRealtime();private boolean firstCatalogueFrame=false;
    private final ExecutorService network=new ThreadPoolExecutor(4,4,0,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(24),new ThreadPoolExecutor.AbortPolicy()),images=new ThreadPoolExecutor(2,2,0,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(24),new ThreadPoolExecutor.AbortPolicy());
    private final ExecutorService detailWork=new ThreadPoolExecutor(2,2,0,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(8),new ThreadPoolExecutor.AbortPolicy());
    private final Map<String,List<JSONObject>> catalogueCache=new HashMap<>();
    private final Map<String,Long> cacheTimes=new HashMap<>();
    // Screen snapshots contain data and layout state only; never keep detached Views.
    private static final class BrowseState {
        List<JSONObject> items; Parcelable layout; int scrollY,page; boolean hasMore; long loadedAt;
    }
    private final LinkedHashMap<String,BrowseState> browseStates=new LinkedHashMap<>(8,.75f,true);
    private String activeBrowseKey;private List<JSONObject> visibleTitles=Collections.emptyList();private long browseLoadedAt;
    private boolean resumeSelectionPending;
    private boolean recoveringSource;private int recoveryRequest;private long lastRecoveryAt;
    private final LruCache<String,Bitmap> bitmapCache=new LruCache<String,Bitmap>(12*1024*1024){protected int sizeOf(String key,Bitmap bitmap){return bitmap.getByteCount();}};
    private ArtworkLoader artworkLoader;
    private Library library;private LibraryTransfer libraryTransfer;private SubtitleCache subtitleCache;private int downloadLookupGeneration=-1;private Api api;private UiCache uiCache;private float uiScale=1f;private boolean lowMemoryDevice=false;
    private LinearLayout portraitChrome;private TextView portraitClock;private ImageButton portraitPause;
    private LinearLayout watchLayout;private ScrollView watchInfo;
    private FrameLayout root,playerRoot;private ViewGroup episodeDrawer;
    private LinearLayout shell,content,controls,playerButtons,bottomNav,playerActionRow;
    private LinearLayout playerTransport;
    private TextView status,clock,titleLabel;
    private RecyclerView grid;private Dialog episodeDialog;private LinearLayout playerTopbar;private TextView gestureFeedback;private View videoContent;private float videoZoom=1f,videoPanX=0,videoPanY=0,restoreBrightness=Float.NaN;private boolean holdPreview=false,holdWasPlaying=false;private long holdStarted=0,holdLast=0,holdTarget=0;private int holdDirection=0;private boolean swipeSeeking=false,swipeWasPlaying=false;private long swipeOrigin=0,swipeTarget=0;
    private PlayerVolume playerVolume;private PlayerLevelSlider volumeHud;private boolean boostUnavailableShown=false;
    private final Runnable hideVolumeHud=this::fadeVolumeHud;
    private ExoPlayer player;private PlayerView video;private MediaSession mediaSession;
    private ProgressBar buffering;
    private SeekBar seek;private Button pauseButton;private HorizontalScrollView playerSettingsScroll;private boolean keyboardNavigation;private final Map<Dialog,Runnable> openSheets=new HashMap<>();
    private JSONObject subject,currentAudio;
    private TitleLink pendingTitleLink;
    private final WatchRecommendations watchRecommendations=new WatchRecommendations();
    private String recommendationsTitle="";private boolean recommendationsFamily;
    private WatchRecommendations.Ticket recommendationTicket;private boolean recommendationsLoading,recommendationsFailed;
    private List<JSONObject> streams=new ArrayList<>(),captions=new ArrayList<>();
    private final TreeMap<Integer,int[]> seasons=new TreeMap<>();
    private String route="Discover",query="";private String searchOrigin="Discover",hotTab="";private AutoCompleteTextView searchInput;private JSONObject hotSearchFeed;private long hotSearchAt;private LinearLayout searchDiscovery;

    private volatile int generation=0;private int captionRequest=0,captionListRequest=0;
    private int season=0,episode=0,page=1,streamIndex=0;
    private JSONObject filters=new JSONObject();
    private boolean catalogueLoading=false,catalogueHasMore=true,playbackNeedsDetail=false,detailResolved=false;
    private long catalogueRetryAfter=0;
    private int bg=0xff090e12,panel=0xff10181e,ink=0xfff0f5f7,accent=0xff48e6b0,secondary=0xffa2b3be,surface=0xff19242c,selectionColor=0xff204238,heroColor=0xff09191d;
    private String themeKey="obsidian",themeName="Obsidian Cinema",themeLayout="sidebar";
    private List<JSONObject> heroSlides=new ArrayList<>();
    private int heroIndex=0;
    private final Set<String> failedFeatured=new HashSet<>();
    private final Set<String> offeredFeatured=new HashSet<>();
    private long spotlightRetryAt;
    private LinearLayout homeChrome;private HeroHeader heroHeader;
    private boolean visibleControls=false,drawerOpen=false,dragging=false,stopped=false,selectionMode=false,nextHintShown=false;
    private final Set<String> selected=new HashSet<>();private Runnable selectionRefresh;
    private long pendingSeek=-1,lastSave=0,lastRemoteInput=0;
    private final Runnable hideControls=this::maybeHideControls;
    private final Runnable doSeek=()->{if(player!=null&&pendingSeek>=0){long target=Policies.seekPosition(pendingSeek,player.getDuration());pendingSeek=-1;if(target>=0)player.seekTo(target);}};
    private final Runnable showBuffer=()->{if(player!=null&&player.getPlaybackState()==Player.STATE_BUFFERING)buffering.setVisibility(View.VISIBLE);};
    interface Failure{void accept(Exception error);} interface Work<T>{T run()throws Exception;} interface Result<T>{void accept(T value)throws Exception;}
    private <T> void work(Work<T> task,Result<T> result){work(task,result,this::problem);}
    private <T> void work(Work<T> task,Result<T> result,Failure failure){workOn(network,task,result,failure);}
    private <T> void workOn(ExecutorService executor,Work<T> task,Result<T> result,Failure failure){final int request=generation;try{executor.execute(()->{if(request!=generation||Thread.currentThread().isInterrupted())return;try{T value=task.run();ui.post(()->{if(!isFinishing()&&!isDestroyed()&&request==generation)try{result.accept(value);}catch(Exception error){problem(error);}});}catch(Exception error){ui.post(()->{if(!isFinishing()&&!isDestroyed()&&request==generation)failure.accept(error);});}});}catch(RejectedExecutionException busy){failure.accept(new IOException("Please try again in a moment."));}}
    @Override public void onCreate(Bundle saved){super.onCreate(saved);uiScale=1f;ActivityManager memory=(ActivityManager)getSystemService(ACTIVITY_SERVICE);ActivityManager.MemoryInfo capacity=new ActivityManager.MemoryInfo();if(memory!=null)memory.getMemoryInfo(capacity);lowMemoryDevice=memory!=null&&(memory.isLowRamDevice()||memory.getMemoryClass()<=128||capacity.totalMem>0&&capacity.totalMem<=2L*1024*1024*1024);applyMemoryPolicy(lowMemoryDevice);subtitleCache=new SubtitleCache(new File(getFilesDir(),"subtitles"));images.execute(subtitleCache::trim);immersive();
        libraryTransfer=new LibraryTransfer(this,()->library,()->{if(library==null)recreate();else browse("Settings");});
        try{AppLogos.restore(this);library=new Library(this);library.setSaveFailureListener(error->ui.post(()->{if(!isFinishing()&&!isDestroyed())toast("Changes could not be saved. Free some storage and try again.");}));uiCache=new UiCache(this,lowMemoryDevice,!adultAllowed());api=new Api(library.data.getString("identity"),uiCache,new GuestSession(this,library.data.getString("identity")));api.setFamilyMode(!adultAllowed());final Api startupApi=api;network.execute(startupApi::restoreCachedDetails);library.save();applyTheme();root=new FrameLayout(this);root.setBackgroundColor(bg);setContentView(root);installInsets();PushPreferences.initialize(this);browse("Discover");handleTitleIntent(getIntent());UpdateNotice.check(this,root,()->player!=null,false);}catch(Exception error){if(error instanceof Library.ReadFailure)showLibraryRecovery();else{TextView fallback=new TextView(this);fallback.setText("MovieBox could not start. Your saved data has been kept. Please reopen the app.");setContentView(fallback);}}
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);if(root!=null&&library!=null&&api!=null)handleTitleIntent(intent);}
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grants){super.onRequestPermissionsResult(requestCode,permissions,grants);PushPreferences.permissionResult(this,requestCode,grants);}
    private void handleTitleIntent(Intent intent){
        String push=PushPreferences.navigation(this,intent);
        if("release".equals(push)){UpdateNotice.check(this,root,()->player!=null,true);return;}
        if("daily".equals(push)){browse("Discover");return;}
        if(intent==null||!Intent.ACTION_VIEW.equals(intent.getAction()))return;
        TitleLink link=TitleLink.parse(intent.getDataString());
        if(link==null){toast("This MovieBox link is not valid.");return;}
        try{JSONObject item=new JSONObject().put("subjectId",link.subjectId).put("subjectType",link.season>0?2:1).put("title","MovieBox");openDetail(item,true,link);}
        catch(JSONException invalid){toast("This MovieBox link could not be opened.");}
    }
    private void showLibraryRecovery(){
        root=new FrameLayout(this);root.setBackgroundColor(bg);setContentView(root);installInsets();ScrollView scroll=new ScrollView(this);LinearLayout body=column();body.setPadding(dp(24),dp(28),dp(24),dp(28));body.addView(text("Your saved data needs attention",24));body.addView(text("MovieBox could not read My list and watch history. Your original files have been kept. Restore a backup, or save the damaged files before choosing to start fresh.",15));
        body.addView(settingRow("Restore a backup","Choose a MovieBox library backup",libraryTransfer::restore));body.addView(settingRow("Save damaged data","Private recovery file; keep it safe",()->libraryTransfer.export(true)));body.addView(settingRow("Start a new library","Requires confirmation; original files stay preserved",libraryTransfer::confirmReset));scroll.addView(body);root.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(libraryTransfer!=null)libraryTransfer.result(request,result,data);}
    void applyMemoryPolicy(boolean low){lowMemoryDevice=low;bitmapCache.resize((low?4:12)*1024*1024);ThreadPoolExecutor tasks=(ThreadPoolExecutor)network;int workers=low?2:4;if(workers>tasks.getMaximumPoolSize())tasks.setMaximumPoolSize(workers);tasks.setCorePoolSize(workers);tasks.setMaximumPoolSize(workers);ThreadPoolExecutor art=(ThreadPoolExecutor)images;int loaders=low?1:2;if(loaders>art.getMaximumPoolSize())art.setMaximumPoolSize(loaders);art.setCorePoolSize(loaders);art.setMaximumPoolSize(loaders);}
    private void immersive(){getWindow().getDecorView().setSystemUiVisibility(player!=null&&landscapePlayer()?View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY:homeChrome!=null&&Build.VERSION.SDK_INT<30?View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN:View.SYSTEM_UI_FLAG_VISIBLE);getWindow().setStatusBarColor(homeChrome==null?bg:Color.TRANSPARENT);getWindow().setNavigationBarColor(bg);if(root!=null){if(player!=null&&landscapePlayer())root.setPadding(0,0,0,0);root.requestApplyInsets();}}
    private void installInsets(){if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);root.setOnApplyWindowInsetsListener((view,insets)->{if(player!=null&&landscapePlayer()){view.setPadding(0,0,0,0);view.post(this::updatePlayerDensity);return insets;}int top,bottom,left,right;boolean keyboard=false;if(Build.VERSION.SDK_INT>=30){android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());android.graphics.Insets ime=insets.getInsets(WindowInsets.Type.ime());top=bars.top;bottom=Math.max(bars.bottom,ime.bottom);left=bars.left;right=bars.right;keyboard=insets.isVisible(WindowInsets.Type.ime());}else{top=insets.getSystemWindowInsetTop();bottom=insets.getSystemWindowInsetBottom();left=insets.getSystemWindowInsetLeft();right=insets.getSystemWindowInsetRight();keyboard=bottom>dp(120);}view.setPadding(left,homeChrome==null?top:0,right,bottom);if(homeChrome!=null)homeChrome.setPadding(0,top,0,0);if(bottomNav!=null)bottomNav.setVisibility(keyboard||route.equals("Search")?View.GONE:View.VISIBLE);return insets;});root.requestApplyInsets();}

    private boolean largeText(){return getResources().getConfiguration().fontScale>1.3f;}
    private int captionHeight(){return Math.max(dp(42),Math.round(12*getResources().getDisplayMetrics().scaledDensity*2.5f)+dp(8));}
    private int headingHeight(){return Math.max(dp(48),Math.round(24*getResources().getDisplayMetrics().scaledDensity*1.25f)+dp(8));}
    private int dp(float value){return Math.round(value*getResources().getDisplayMetrics().density*uiScale);}
    private GradientDrawable rounded(int color){GradientDrawable shape=new GradientDrawable();shape.setColor(color);shape.setCornerRadius(dp(12));return shape;}
    private TextView text(String value,float size){TextView view=new TextView(this);view.setText(value);view.setTextSize(size*uiScale);view.setTextColor(ink);if(size>=22&&themeKey.equals("eclipse"))view.setTypeface(Typeface.SERIF);view.setPadding(0,dp(4),0,dp(4));return view;}
    private LinearLayout column(){LinearLayout view=new LinearLayout(this);view.setOrientation(LinearLayout.VERTICAL);return view;}
    private LinearLayout row(){LinearLayout view=new LinearLayout(this);view.setOrientation(LinearLayout.HORIZONTAL);view.setGravity(Gravity.CENTER_VERTICAL);return view;}
    private void accessibleFocus(View view){view.setFocusable(true);view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);if(!(view instanceof Button)&&!(view instanceof ImageButton))view.setAccessibilityDelegate(new View.AccessibilityDelegate(){@Override public void onInitializeAccessibilityNodeInfo(View target,android.view.accessibility.AccessibilityNodeInfo info){super.onInitializeAccessibilityNodeInfo(target,info);info.setClassName(Button.class.getName());}});view.setOnFocusChangeListener((target,focused)->{if(focused){GradientDrawable outer=rounded(Color.TRANSPARENT);outer.setStroke(dp(4),bg);GradientDrawable inner=rounded(Color.TRANSPARENT);inner.setStroke(dp(2),accent);target.setForeground(new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{outer,inner}));}else target.setForeground(null);});}
    private Button button(String label,String description,Runnable action){Button button=new Button(this);button.setText(label);button.setStateListAnimator(null);if(Build.VERSION.SDK_INT>=26)button.setDefaultFocusHighlightEnabled(false);button.setTextSize(13*uiScale);button.setAllCaps(false);button.setTextColor(ink);button.setContentDescription(description);button.setMinWidth(dp(48));button.setMinimumWidth(dp(48));button.setMinHeight(dp(48));button.setMinimumHeight(dp(48));button.setPadding(dp(12),0,dp(12),0);button.setBackground(rounded(panel));button.setFocusable(true);android.graphics.drawable.StateListDrawable states=new android.graphics.drawable.StateListDrawable();GradientDrawable focused=rounded(selectionColor);focused.setStroke(dp(2),accent);states.addState(new int[]{android.R.attr.state_focused},focused);states.addState(new int[]{},rounded(panel));button.setBackground(states);accessibleFocus(button);button.setOnClickListener(v->action.run());return button;}
    private void focusEffect(View view,float scale){view.setOnFocusChangeListener((v,hasFocus)->{v.animate().scaleX(hasFocus?scale:1).scaleY(hasFocus?scale:1).translationY(hasFocus?-dp(2):0).setDuration(130).start();v.setElevation(hasFocus?dp(8):0);if(v instanceof Button){((Button)v).setTextColor(hasFocus?accent:ink);v.setBackground(rounded(hasFocus?selectionColor:panel));}});}
    private void addButton(LinearLayout parent,Button button){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(48));lp.setMargins(0,0,dp(8),0);parent.addView(button,lp);}
    private void applyTheme(){bg=0xff101114;panel=0xff25262a;surface=0xff191a1e;ink=0xfff5f5f5;accent=0xff2feda1;secondary=0xffadb0b6;selectionColor=0xff214436;heroColor=0xff101114;themeKey="obsidian";themeName="MovieBox";themeLayout="phone";}

    private ImageView brandLogo(){ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImageDrawable(AppLogos.drawable(this));return image;}

    private void appShell(String heading){
        if(artworkLoader!=null)artworkLoader.clearTargets();if(heroHeader!=null)heroHeader.stop();heroHeader=null;homeChrome=null;root.removeAllViews();grid=null;activeBrowseKey=null;bottomNav=null;immersive();
        shell=column();root.addView(shell,new FrameLayout.LayoutParams(-1,-1));
        if(heading.equals("Discover")){
            homeChrome=column();immersive();homeChrome.setBackgroundColor(Color.TRANSPARENT);shell.addView(homeChrome,new LinearLayout.LayoutParams(-1,-2));
            LinearLayout top=row();top.setPadding(dp(16),dp(8),dp(16),dp(8));top.addView(brandLogo(),new LinearLayout.LayoutParams(dp(40),dp(48)));
            Button search=button("Search movies and TV shows","Search catalogue",()->browse("Search"));search.setCompoundDrawables(new NavIcon("Search",secondary,dp(18)),null,null,null);search.setCompoundDrawablePadding(dp(10));search.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);search.setTextColor(secondary);search.setSingleLine(false);search.setMaxLines(2);search.setPadding(dp(12),dp(8),dp(12),dp(8));LinearLayout.LayoutParams searchLp=new LinearLayout.LayoutParams(0,-2,1);searchLp.leftMargin=dp(12);top.addView(search,searchLp);search.setBackground(rounded(0x66585b5b));homeChrome.addView(top);
        }else if(!heading.equals("Search")){
            LinearLayout header=row();header.setPadding(dp(12),dp(6),dp(16),dp(6));boolean detail=heading.equals("Details");
            if(detail){ImageButton back=new ImageButton(this);back.setImageDrawable(new NavIcon("Back",ink,dp(24)));back.setScaleType(ImageView.ScaleType.CENTER);back.setBackgroundColor(Color.TRANSPARENT);back.setPadding(dp(12),dp(12),dp(12),dp(12));back.setContentDescription("Back to browsing");accessibleFocus(back);back.setOnClickListener(v->browse(route));header.addView(back,new LinearLayout.LayoutParams(dp(48),dp(48)));}
            titleLabel=text(detail&&subject!=null?subject.optString("title"):heading.equals("Settings")?"Me":heading,detail?17:24);titleLabel.setTypeface(null,Typeface.BOLD);titleLabel.setGravity(Gravity.CENTER_VERTICAL);titleLabel.setIncludeFontPadding(false);titleLabel.setPadding(0,0,0,0);titleLabel.setMaxLines(1);titleLabel.setEllipsize(TextUtils.TruncateAt.END);header.addView(titleLabel,new LinearLayout.LayoutParams(0,headingHeight(),1));
            if(route.equals("Movies")||route.equals("TV Shows")){if(!detail){addButton(header,button("Filters","Filter catalogue",this::filterDialog));Button search=button("","Search catalogue",()->browse("Search"));search.setCompoundDrawables(new NavIcon("Search",ink,dp(19)),null,null,null);search.setBackgroundColor(Color.TRANSPARENT);header.addView(search,new LinearLayout.LayoutParams(dp(48),dp(48)));}}
            if(!detail&&(route.equals("My list")||route.equals("History"))){addButton(header,button(selectionMode?"Done":"Select","Select titles",()->{selectionMode=!selectionMode;selected.clear();browse(route);}));}shell.addView(header);
        }
        if(heading.equals("Discover")||heading.equals("Movies")||heading.equals("TV Shows")){
            HorizontalScrollView tabs=new HorizontalScrollView(this);tabs.setHorizontalScrollBarEnabled(false);LinearLayout tabRow=row();tabRow.setPadding(dp(4),0,dp(8),0);
            for(String tab:new String[]{"Discover","Movies","TV Shows","My list","History"}){Button b=button(tab.equals("Discover")?"Trending":tab.equals("Movies")?"Movies":tab.equals("TV Shows")?"TV Shows":tab,tab,()->browse(tab));b.setTextSize(14);b.setBackgroundColor(Color.TRANSPARENT);b.setSelected(tab.equals(route));b.setContentDescription((tab.equals("Discover")?"Trending":tab)+(tab.equals(route)?", selected":""));b.setTextColor(tab.equals(route)?accent:secondary);if(tab.equals(route))b.setTypeface(null,Typeface.BOLD);addButton(tabRow,b);}tabs.addView(tabRow);if(homeChrome!=null)homeChrome.addView(tabs,new LinearLayout.LayoutParams(-1,dp(48)));else shell.addView(tabs,new LinearLayout.LayoutParams(-1,dp(48)));
        }
        content=column();shell.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        status=text("",12);status.setTextColor(secondary);status.setPadding(dp(16),dp(3),dp(16),dp(3));status.setVisibility(View.GONE);status.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence text,int a,int b,int c){String value=text.toString().toLowerCase(Locale.ROOT);status.setVisibility(value.contains("loading")||value.contains("opening")||value.contains("searching")||value.contains("unavailable")||value.contains("failed")||value.contains("could not")||value.contains("couldn't")||value.contains("retry")||value.contains("scroll again")?View.VISIBLE:View.GONE);}public void afterTextChanged(Editable e){}});shell.addView(status);
        bottomNav=row();bottomNav.setBackgroundColor(surface);bottomNav.setPadding(dp(8),dp(2),dp(8),dp(2));
        for(String nav:new String[]{"Discover","Downloads","Settings"}){String label=nav.equals("Discover")?"Home":nav.equals("Downloads")?"Downloads":"Me";LinearLayout item=column();item.setGravity(Gravity.CENTER);item.setPadding(0,dp(6),0,dp(2));ImageView icon=new ImageView(this);icon.setImageDrawable(new NavIcon(nav.equals("Settings")?"Me":nav,route.equals(nav)?accent:secondary,dp(25)));icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);item.addView(icon,new LinearLayout.LayoutParams(dp(25),dp(25)));TextView text=text(label,12);text.setGravity(Gravity.CENTER);text.setTextColor(route.equals(nav)?accent:secondary);text.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);item.addView(text);item.setSelected(route.equals(nav));item.setContentDescription(label+(route.equals(nav)?", selected":""));accessibleFocus(item);item.setClickable(true);item.setOnClickListener(v->browse(nav));item.setMinimumHeight(dp(60));bottomNav.addView(item,new LinearLayout.LayoutParams(0,-2,1));}shell.addView(bottomNav);bottomNav.setVisibility(heading.equals("Search")?View.GONE:View.VISIBLE);root.requestApplyInsets();UpdateNotice.presentPending(this,root,()->player!=null);
    }

    private void browse(String name){saveBrowseState();if(name.equals("Search")&&!route.equals("Search"))searchOrigin=route.equals("Movies")||route.equals("TV Shows")||route.equals("My list")||route.equals("History")?route:"Discover";if(route.equals("Search")&&!name.equals("Search"))query="";if(!route.equals(name)){selectionMode=false;selected.clear();}setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);releasePlayer();generation++;((ThreadPoolExecutor)network).getQueue().clear();route=name;subject=null;page=1;catalogueLoading=false;catalogueHasMore=true;catalogueRetryAfter=0;if(!name.equals("History")&&!name.equals("My list")){selectionMode=false;selected.clear();}appShell(name);
        if(name.equals("Downloads")){content.addView(PhoneDownloads.screen(this,this::openDownloaded,(item,se,ep,quality)->requestDownload(item,se,ep,quality,true)),new LinearLayout.LayoutParams(-1,-1));return;}if(name.equals("Settings")){settings();return;}if(name.equals("Search")){searchScreen();return;}
        if(name.equals("My list")||name.equals("History")){try{List<JSONObject> listing=library.listing(name.equals("History")?"history":"list");BrowseState saved=browseStates.get(browseKey());if(saved!=null)restoreBrowseState(saved,listing);else showTitles(listing,false);}catch(Exception e){problem(e);}return;}
        String key=name+"|family-v2:"+(!adultAllowed())+filters.toString();BrowseState restored=browseStates.get(browseKey());
        if(restored!=null){restoreBrowseState(restored,restored.items);if(System.currentTimeMillis()-restored.loadedAt<300000)return;}
        List<JSONObject> cached=catalogueCache.get(key);if(restored==null&&cached!=null){browseLoadedAt=cacheTimes.containsKey(key)?cacheTimes.get(key):0L;showTitles(cached,false);if(System.currentTimeMillis()-(cacheTimes.containsKey(key)?cacheTimes.get(key):0L)<300000)return;}
        status.setText("");final int requestedGeneration=generation;final JSONObject requestedFilters;try{requestedFilters=new JSONObject(filters.toString());}catch(Exception invalid){return;}
        if(restored==null&&cached==null&&uiCache!=null&&api.getClass()==Api.class)try{network.execute(()->{List<JSONObject> disk=uiCache.readCatalogue(key);if(disk!=null&&!disk.isEmpty())ui.post(()->{if(generation==requestedGeneration&&!isDestroyed()&&!catalogueCache.containsKey(key)){catalogueCache.put(key,disk);cacheTimes.put(key,0L);showTitles(disk,false);}});});}catch(RejectedExecutionException ignored){}
        work(()->{List<JSONObject> result=name.equals("Discover")?api.home():api.catalogue(name.equals("Movies")?1:2,1,requestedFilters);if(uiCache!=null&&api.getClass()==Api.class&&!result.isEmpty())uiCache.writeCatalogue(key,result);return result;},items->{List<JSONObject> before=catalogueCache.get(key);catalogueCache.put(key,items);cacheTimes.put(key,System.currentTimeMillis());browseLoadedAt=System.currentTimeMillis();
            if(restored!=null)refreshRestoredCatalogue(items);
            else if(before==null||!catalogueFingerprint(before).equals(catalogueFingerprint(items)))showTitles(items,false);status.setText("");});}
    private void refreshRestoredCatalogue(List<JSONObject> freshItems){
        if(grid!=null&&grid.getAdapter() instanceof Posters){
            Posters adapter=(Posters)grid.getAdapter();GridLayoutManager layout=(GridLayoutManager)grid.getLayoutManager();
            int anchor=layout.findFirstVisibleItemPosition(),offset=0;String anchorId="";
            if(anchor>=0&&anchor<adapter.items.size()){anchorId=adapter.items.get(anchor).optString("subjectId");View view=layout.findViewByPosition(anchor);if(view!=null)offset=layout.getDecoratedTop(view)-((RecyclerView.LayoutParams)view.getLayoutParams()).topMargin-grid.getPaddingTop();}
            Map<String,JSONObject> fresh=new HashMap<>();Set<String> seen=new HashSet<>();for(JSONObject item:adapter.items)seen.add(item.optString("subjectId"));
            List<JSONObject> added=new ArrayList<>();for(JSONObject item:freshItems){String id=item.optString("subjectId");fresh.put(id,item);if(seen.add(id))added.add(item);}
            for(int i=0;i<adapter.items.size();i++){JSONObject item=adapter.items.get(i);if(fresh.containsKey(item.optString("subjectId")))adapter.items.set(i,fresh.get(item.optString("subjectId")));}
            // Retain the adapter: an in-flight later page owns this exact data set.
            adapter.items.addAll(0,added);if(!added.isEmpty())adapter.notifyItemRangeInserted(0,added.size());adapter.notifyItemRangeChanged(added.size(),adapter.items.size()-added.size());
            if(!anchorId.isEmpty())for(int i=0;i<adapter.items.size();i++)if(anchorId.equals(adapter.items.get(i).optString("subjectId"))){layout.scrollToPositionWithOffset(i,offset);break;}
        }else{saveBrowseState();BrowseState current=browseStates.get(browseKey());if(current!=null)restoreBrowseState(current,freshItems);}
    }
    private String browseKey(){return (route.equals("Search")?"Search:"+query:route+filters.toString())+"|family-v2:"+(!adultAllowed());}
    private void saveBrowseState(){
        if(activeBrowseKey==null||subject!=null||content==null)return;
        BrowseState state=new BrowseState();state.items=new ArrayList<>(visibleTitles);state.page=page;state.hasMore=catalogueHasMore;state.loadedAt=browseLoadedAt;
        if(grid!=null&&grid.isAttachedToWindow()&&grid.getAdapter() instanceof Posters){state.items=new ArrayList<>(((Posters)grid.getAdapter()).items);state.layout=grid.getLayoutManager().onSaveInstanceState();}
        else if(content.getChildCount()>0&&content.getChildAt(0) instanceof ScrollView)state.scrollY=content.getChildAt(0).getScrollY();
        browseStates.put(activeBrowseKey,state);while(browseStates.size()>8)browseStates.remove(browseStates.keySet().iterator().next());
    }
    private void restoreBrowseState(BrowseState state,List<JSONObject> titles){
        page=state.page;catalogueHasMore=state.hasMore;browseLoadedAt=state.loadedAt;showTitles(titles,false);
        if(grid!=null&&state.layout!=null)grid.getLayoutManager().onRestoreInstanceState(state.layout);
        else if(content.getChildCount()>0&&content.getChildAt(0) instanceof ScrollView){ScrollView scroll=(ScrollView)content.getChildAt(0);scroll.post(()->scroll.scrollTo(0,state.scrollY));}
    }
    private String catalogueFingerprint(List<JSONObject> items){StringBuilder out=new StringBuilder();for(JSONObject item:items){for(String key:new String[]{"subjectId","subjectType","title","releaseDate","genre","imdbRatingValue","countryName"})out.append(item.optString(key)).append('|');for(String field:HomeSpotlight.FIELDS)out.append(item.optString(field)).append('|');out.append(coverUrl(item)).append('|').append(bannerUrl(item));for(String kind:new String[]{"cover","banner"}){JSONObject art=item.optJSONObject(kind);if(art!=null)out.append('|').append(art.optInt("width")).append('x').append(art.optInt("height"));}out.append(';');}return out.toString();}
    private void showTitles(List<JSONObject> titles,boolean append){titles=allowedTitles(titles);
        if(!append){activeBrowseKey=browseKey();visibleTitles=new ArrayList<>(titles);grid=null;}
        if(!titles.isEmpty()&&!firstCatalogueFrame){firstCatalogueFrame=true;final View measured=content;measured.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){public boolean onPreDraw(){if(measured.getViewTreeObserver().isAlive())measured.getViewTreeObserver().removeOnPreDrawListener(this);android.util.Log.i("MovieBoxPerf","first_catalogue_frame_ms="+(SystemClock.elapsedRealtime()-createdAt));return true;}});}
        if(append&&grid!=null&&grid.getAdapter() instanceof Posters){Posters adapter=(Posters)grid.getAdapter();Set<String> ids=new HashSet<>();for(JSONObject item:adapter.items)ids.add(item.optString("subjectId"));for(JSONObject item:titles)if(ids.add(item.optString("subjectId")))adapter.items.add(item);adapter.notifyDataSetChanged();return;}
        content.removeAllViews();if(selectionMode&&(route.equals("My list")||route.equals("History")))selectionToolbar(titles);if(route.equals("Discover")&&!append&&!titles.isEmpty()){mobileHome(titles);return;}if(titles.isEmpty()){TextView empty=text(route.equals("Search")?"No matches. Try another title.":"Nothing here yet. Browse titles to get started.",15);empty.setTextColor(secondary);empty.setPadding(dp(16),dp(20),dp(16),dp(20));content.addView(empty);return;}
        grid=new RecyclerView(this);boolean landscapeCards=false;int columns=getResources().getConfiguration().screenWidthDp>=600?5:3;grid.setLayoutManager(new GridLayoutManager(this,columns));grid.setClipToPadding(false);grid.setPadding(dp(10),dp(6),dp(10),dp(16));grid.setItemAnimator(null);grid.setAdapter(new Posters(titles,landscapeCards,columns));content.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
        if(route.equals("Movies")||route.equals("TV Shows")){grid.addOnScrollListener(new RecyclerView.OnScrollListener(){@Override public void onScrolled(RecyclerView view,int dx,int dy){if(dy>0)maybeLoadCataloguePage();}});grid.post(this::maybeLoadCataloguePage);}
    }
    private void selectionToolbar(List<JSONObject> titles){LinearLayout toolbar=row();toolbar.setPadding(dp(12),0,dp(12),dp(8));boolean all=!titles.isEmpty()&&selected.size()==titles.size();Button selectAll=button(all?"Clear":"Select all",all?"Clear selection":"Select all",()->{if(selected.size()==titles.size())selected.clear();else for(JSONObject item:titles)selected.add(item.optString("subjectId"));showTitles(titles,false);});toolbar.addView(selectAll,new LinearLayout.LayoutParams(-2,dp(48)));TextView count=text(selected.size()+" selected",13);count.setGravity(Gravity.CENTER);toolbar.addView(count,new LinearLayout.LayoutParams(0,dp(48),1));Button remove=button("Remove","Remove selected",this::removeSelected);remove.setTextColor(0xffffa3a3);remove.setEnabled(!selected.isEmpty());remove.setAlpha(selected.isEmpty()?.45f:1f);toolbar.addView(remove,new LinearLayout.LayoutParams(-2,dp(48)));selectionRefresh=()->{boolean every=!titles.isEmpty()&&selected.size()==titles.size();selectAll.setText(every?"Clear":"Select all");selectAll.setContentDescription(every?"Clear selection":"Select all");count.setText(selected.size()+" selected");remove.setEnabled(!selected.isEmpty());remove.setAlpha(selected.isEmpty()?.45f:1f);};content.addView(toolbar);}
    private void maybeLoadCataloguePage(){
        if(!(route.equals("Movies")||route.equals("TV Shows"))||catalogueLoading||!catalogueHasMore||grid==null||!(grid.getAdapter() instanceof Posters)||SystemClock.elapsedRealtime()<catalogueRetryAfter)return;
        Posters adapter=(Posters)grid.getAdapter();int last=-1;RecyclerView.LayoutManager manager=grid.getLayoutManager();
        if(manager instanceof GridLayoutManager)last=((GridLayoutManager)manager).findLastVisibleItemPosition();
        else if(manager instanceof StaggeredGridLayoutManager)for(int n:((StaggeredGridLayoutManager)manager).findLastVisibleItemPositions(null))last=Math.max(last,n);
        if(last<0||last<adapter.getItemCount()-Math.max(4,adapter.columns*2))return;
        final int request=generation,next=page+1,type=route.equals("Movies")?1:2;final JSONObject requestedFilters;
        try{requestedFilters=new JSONObject(filters.toString());}catch(JSONException error){return;}
        catalogueLoading=true;status.setText("Loading more\u2026");
        try{network.execute(()->{try{List<JSONObject> batch=api.catalogue(type,next,requestedFilters);ui.post(()->{
            if(request!=generation||isDestroyed())return;catalogueLoading=false;Set<String> seen=new HashSet<>();for(JSONObject item:adapter.items)seen.add(item.optString("subjectId"));int before=adapter.items.size();
            for(JSONObject item:batch)if(seen.add(item.optString("subjectId")))adapter.items.add(item);int added=adapter.items.size()-before;page=next;catalogueHasMore=added>0;
            if(added>0)adapter.notifyItemRangeInserted(before,added);status.setText("");if(added>0)grid.post(this::maybeLoadCataloguePage);
        });}catch(Exception error){ui.post(()->{if(request!=generation||isDestroyed())return;catalogueLoading=false;catalogueRetryAfter=SystemClock.elapsedRealtime()+5000;status.setText("Couldn't load more. Scroll again to retry.");});}});}catch(RejectedExecutionException busy){catalogueLoading=false;catalogueRetryAfter=SystemClock.elapsedRealtime()+3000;status.setText("Scroll again to load more titles.");}
    }
    private void dropFailedFeature(){
        if(subject!=null&&offeredFeatured.contains(subject.optString("subjectId")))failedFeatured.add(subject.optString("subjectId"));
    }
    private void mobileHome(List<JSONObject> titles){
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setTag("home-feed");scroll.setClipToPadding(false);LinearLayout body=column();
        List<JSONObject> pool=HomeSpotlight.picks(titles,failedFeatured,System.currentTimeMillis(),new Random());
        final List<JSONObject> featured=new ArrayList<>();final int[] index={0};final boolean[] autoScrolling={false};
        FrameLayout hero=new FrameLayout(this);hero.setBackgroundColor(bg);ImageView art=new SpotlightArtwork(this);FrameLayout.LayoutParams artLp=new FrameLayout.LayoutParams(-1,-1);artLp.bottomMargin=dp(36);hero.addView(art,artLp);View shade=new View(this);shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,new int[]{0xff101114,0x00101114}));FrameLayout.LayoutParams shadeLp=new FrameLayout.LayoutParams(-1,-1);shadeLp.bottomMargin=dp(36);hero.addView(shade,shadeLp);
        View headerShade=new View(this);headerShade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xb3101114,0x60101114,0x00101114}));hero.addView(headerShade,new FrameLayout.LayoutParams(-1,dp(160),Gravity.TOP));
        int previewWidth=dp(Math.max(250,getResources().getConfiguration().screenWidthDp*.74f));RecyclerView preview=new RecyclerView(this);preview.setPadding(dp(16),0,dp(16),dp(8));preview.setClipToPadding(false);preview.setItemAnimator(null);preview.setItemViewCacheSize(lowMemoryDevice?1:2);LinearLayoutManager previewLayout=new LinearLayoutManager(this,RecyclerView.HORIZONTAL,false);preview.setLayoutManager(previewLayout);
        preview.setAdapter(new RecyclerView.Adapter<FeaturedHolder>(){
            public FeaturedHolder onCreateViewHolder(ViewGroup parent,int type){LinearLayout card=row();card.setPadding(dp(8),dp(6),dp(8),dp(6));card.setBackground(rounded(panel));accessibleFocus(card);ImageView mini=new ImageView(PhoneActivity.this);mini.setScaleType(ImageView.ScaleType.CENTER_CROP);mini.setBackground(rounded(surface));mini.setClipToOutline(true);card.addView(mini,new LinearLayout.LayoutParams(dp(42),dp(64)));LinearLayout copy=column();copy.setPadding(dp(10),0,dp(6),0);TextView title=text("",15);title.setTypeface(null,Typeface.BOLD);title.setMaxLines(1);title.setEllipsize(TextUtils.TruncateAt.END);copy.addView(title);TextView meta=text("",12);meta.setTextColor(secondary);copy.addView(meta);card.addView(copy,new LinearLayout.LayoutParams(0,-2,1));Button play=button("\u25B6","Play title",()->{});GradientDrawable circle=new GradientDrawable();circle.setShape(GradientDrawable.OVAL);circle.setColor(accent);play.setBackground(circle);play.setTextColor(bg);play.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,20);play.setPadding(0,0,0,0);card.addView(play,new LinearLayout.LayoutParams(dp(48),dp(48)));RecyclerView.LayoutParams lp=new RecyclerView.LayoutParams(previewWidth,dp(80));lp.rightMargin=dp(8);card.setLayoutParams(lp);return new FeaturedHolder(card,mini,title,meta,play);}
            public void onBindViewHolder(FeaturedHolder holder,int position){JSONObject item=featured.get(position);holder.title.setText(item.optString("title"));String date=item.optString("releaseDate");holder.meta.setText((date.length()>=4?date.substring(0,4):date)+" \u00b7 "+(item.optInt("subjectType")==2?"TV show":"Movie"));holder.itemView.setContentDescription("Play featured title, "+item.optString("title"));holder.itemView.setOnClickListener(v->openDetail(item,true));holder.play.setContentDescription("Play "+item.optString("title"));holder.play.setOnClickListener(v->openDetail(item,true));loadImage(holder.mini,coverUrl(item),160);}
            public void onViewRecycled(FeaturedHolder holder){holder.mini.setTag(null);holder.mini.setImageDrawable(null);}
            public int getItemCount(){return featured.size();}
        });hero.addView(preview,new FrameLayout.LayoutParams(-1,dp(88),Gravity.BOTTOM));
        art.setOnClickListener(v->{if(!featured.isEmpty())openDetail(featured.get(index[0]),true);});
        Runnable updateArt=()->{JSONObject item=featured.get(index[0]);art.setContentDescription("Play featured artwork, "+item.optString("title"));String banner=bannerUrl(item);String location=banner.isEmpty()?coverUrl(item):banner;shade.setVisibility(View.VISIBLE);loadImage(art,location,lowMemoryDevice?640:960);};Runnable update=()->{updateArt.run();autoScrolling[0]=true;androidx.recyclerview.widget.LinearSmoothScroller move=new androidx.recyclerview.widget.LinearSmoothScroller(this){@Override protected int getHorizontalSnapPreference(){return SNAP_TO_START;}};move.setTargetPosition(index[0]);previewLayout.startSmoothScroll(move);};preview.addOnScrollListener(new RecyclerView.OnScrollListener(){@Override public void onScrollStateChanged(RecyclerView view,int state){if(state==RecyclerView.SCROLL_STATE_IDLE||state==RecyclerView.SCROLL_STATE_DRAGGING)autoScrolling[0]=false;}@Override public void onScrolled(RecyclerView view,int dx,int dy){if(autoScrolling[0]||featured.isEmpty())return;int first=previewLayout.findFirstVisibleItemPosition();if(first<0)return;View child=previewLayout.findViewByPosition(first);int selected=Math.min(featured.size()-1,first+(child!=null&&previewLayout.getDecoratedLeft(child)<-previewWidth/2?1:0));if(selected!=index[0]){index[0]=selected;updateArt.run();}}});final Runnable[] rotate={null};rotate[0]=()->{if(hero.isAttachedToWindow()){android.view.accessibility.AccessibilityManager accessibility=(android.view.accessibility.AccessibilityManager)getSystemService(ACCESSIBILITY_SERVICE);boolean reduce=android.provider.Settings.Global.getFloat(getContentResolver(),android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,1f)==0f;if(featured.size()>1&&!reduce&&(accessibility==null||!accessibility.isTouchExplorationEnabled())){index[0]=(index[0]+1)%featured.size();update.run();}ui.postDelayed(rotate[0],7000);}};hero.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){public void onViewAttachedToWindow(View v){ui.postDelayed(rotate[0],7000);}public void onViewDetachedFromWindow(View v){ui.removeCallbacks(rotate[0]);}});
        // Search and category tabs belong to the artwork composition, rather than a separate opaque row.
        if(homeChrome!=null){if(homeChrome.getParent() instanceof ViewGroup)((ViewGroup)homeChrome.getParent()).removeView(homeChrome);hero.addView(homeChrome,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP)); }
        int homeHeroHeight=dp(Math.max(320,Math.min(400,getResources().getConfiguration().screenWidthDp*.86f)));
        art.setVisibility(View.GONE);preview.setVisibility(View.GONE);shade.setVisibility(View.GONE);
        body.addView(hero,new LinearLayout.LayoutParams(-1,dp(152)));
        if(homeChrome!=null){
            LinearLayout chrome=homeChrome;
            chrome.addOnLayoutChangeListener((v,l,t,rr,b,ol,ot,orr,ob)->{
                if(chrome.getParent()!=hero)return;
                int height=featured.isEmpty()?b:Math.max(homeHeroHeight,b+dp(104));
                if(height>0&&hero.getLayoutParams().height!=height){hero.getLayoutParams().height=height;hero.requestLayout();}
            });
        }
        // The rest of Home is usable while the first eligible item is being checked.
        final Api service=api;final int preferred=lowMemoryDevice?720:1080;
        final JSONObject historySnapshot=new JSONObject();
        Set<String> seriesIds=new HashSet<>();
        for(JSONObject row:pool)if(row.optInt("subjectType")==2)seriesIds.add(row.optString("subjectId"));
        JSONObject savedHistory=library.data.optJSONObject("history");
        if(savedHistory!=null&&!seriesIds.isEmpty())for(Iterator<String> it=savedHistory.keys();it.hasNext();){
            String k=it.next();JSONObject entry=savedHistory.optJSONObject(k);
            JSONObject title=entry==null?null:entry.optJSONObject("subject");
            if(title!=null&&seriesIds.contains(title.optString("subjectId")))try{
                historySnapshot.put(k,new JSONObject(entry.toString()));
            }catch(JSONException ignored){}
        }
        class LoadNext implements Runnable {
            int cursor;
            public void run(){
                if(!hero.isAttachedToWindow()||featured.size()>=HomeSpotlight.LIMIT||SystemClock.elapsedRealtime()<spotlightRetryAt)return;
                while(cursor<pool.size()&&coverUrl(pool.get(cursor)).isEmpty()&&bannerUrl(pool.get(cursor)).isEmpty())cursor++;
                if(cursor>=pool.size())return;
                JSONObject pick=pool.get(cursor++);
                work(()->HomeSpotlight.verified(service,pick,historySnapshot,preferred),verified->{
                    if(!hero.isAttachedToWindow())return;
                    if(verified!=null&&!contentBlocked(verified)){
                        offeredFeatured.add(verified.optString("subjectId"));featured.add(verified);
                        preview.getAdapter().notifyItemInserted(featured.size()-1);
                        if(featured.size()==1){
                            art.setVisibility(View.VISIBLE);preview.setVisibility(View.VISIBLE);shade.setVisibility(View.VISIBLE);
                            hero.getLayoutParams().height=Math.max(homeHeroHeight,homeChrome.getHeight()+dp(104));hero.requestLayout();
                            updateArt.run();ui.removeCallbacks(rotate[0]);ui.postDelayed(rotate[0],7000);
                        }
                    }
                    ui.post(this);
                },failure->{
                    if(!hero.isAttachedToWindow())return;
                    if(failure instanceof Api.NoSourcesException){failedFeatured.add(pick.optString("subjectId"));ui.post(this);}
                    else if(failure instanceof Api.ServiceHttpException&&((Api.ServiceHttpException)failure).status==404)ui.post(this);
                    else spotlightRetryAt=SystemClock.elapsedRealtime()+60000;
                });
            }
        }
        hero.post(new LoadNext());
        addHomeCategories(body,titles);
        try{List<JSONObject> history=new ArrayList<>();for(Library.ResumeEntry entry:library.resumeEntries(lowMemoryDevice?12:20))history.add(entry.subject);if(!history.isEmpty())addRail(body,"Continue watching",history,"History");}catch(Exception ignored){}
        List<JSONObject> movies=new ArrayList<>(),series=new ArrayList<>();for(JSONObject item:titles)if(item.optInt("subjectType")==2)series.add(item);else movies.add(item);addRail(body,"New Movies",movies,"Movies");addRail(body,"TV Shows",series,"TV Shows");scroll.addView(body);content.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
    }
    private void addHomeCategories(LinearLayout body,List<JSONObject> titles){
        LinearLayout categories=column();categories.setPadding(dp(12),dp(12),dp(12),dp(12));TextView categoryHeading=text("Categories",16);categoryHeading.setTag("home-category-heading");categoryHeading.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));categoryHeading.setIncludeFontPadding(false);categoryHeading.setGravity(Gravity.CENTER_VERTICAL);categoryHeading.setSingleLine(true);LinearLayout.LayoutParams headingLayout=new LinearLayout.LayoutParams(-1,Math.max(dp(32),(int)Math.ceil(categoryHeading.getTextSize()*1.3f)+dp(4)));headingLayout.bottomMargin=dp(8);categories.addView(categoryHeading,headingLayout);HorizontalScrollView categoryScroll=new HorizontalScrollView(this);categoryScroll.setTag("home-category-chips");categoryScroll.setHorizontalScrollBarEnabled(false);LinearLayout chips=row();for(String genre:new String[]{"All","Action","Comedy","Drama","Thriller","Adventure"}){FrameLayout tile=new FrameLayout(this);tile.setBackground(rounded(surface));tile.setClipToOutline(true);JSONObject match=null;for(JSONObject item:titles)if(genre.equals("All")||item.optString("genre").toLowerCase(Locale.ROOT).contains(genre.toLowerCase(Locale.ROOT))){match=item;break;}if(match!=null){ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);tile.addView(image,new FrameLayout.LayoutParams(-1,-1));loadPoster(image,coverUrl(match));}View tint=new View(this);tint.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xc01a2838,0x77214555}));tile.addView(tint,new FrameLayout.LayoutParams(-1,-1));TextView label=text(genre,16);label.setPadding(dp(10),0,dp(6),0);label.setGravity(Gravity.CENTER_VERTICAL);tile.addView(label,new FrameLayout.LayoutParams(-1,-1));tile.setClickable(true);accessibleFocus(tile);tile.setContentDescription("Browse "+genre);tile.setOnClickListener(v->{try{filters=new JSONObject();if(!genre.equals("All"))filters.put("genre",genre);browse("Movies");}catch(Exception e){problem(e);}});LinearLayout.LayoutParams tileLp=new LinearLayout.LayoutParams(dp(112),dp(56));tileLp.rightMargin=dp(8);chips.addView(tile,tileLp);}categoryScroll.addView(chips);categories.addView(categoryScroll);body.addView(categories);
    }
    private static final class FeaturedHolder extends RecyclerView.ViewHolder {final ImageView mini;final TextView title,meta;final Button play;FeaturedHolder(View root,ImageView mini,TextView title,TextView meta,Button play){super(root);this.mini=mini;this.title=title;this.meta=meta;this.play=play;}}
    private void addRail(LinearLayout body,String heading,List<JSONObject> items,String target){items=allowedTitles(items);if(items.isEmpty())return;LinearLayout section=column();section.setPadding(dp(12),0,dp(12),dp(18));LinearLayout title=row();TextView label=text(heading,18);label.setTypeface(null,Typeface.BOLD);label.setGravity(Gravity.CENTER_VERTICAL);title.addView(label,new LinearLayout.LayoutParams(0,Math.max(dp(48),Math.round(18*getResources().getDisplayMetrics().scaledDensity*1.3f)+dp(8)),1));Button more=button("All ›","See all "+heading,()->browse(target));more.setBackgroundColor(Color.TRANSPARENT);more.setTextColor(secondary);title.addView(more);section.addView(title);HorizontalScrollView horizontal=new HorizontalScrollView(this);horizontal.setHorizontalScrollBarEnabled(false);LinearLayout rail=row();int width=Math.max(104,(getResources().getConfiguration().screenWidthDp-40)/3);for(JSONObject item:items.subList(0,Math.min(lowMemoryDevice?12:20,items.size()))){LinearLayout card=column();ImageView poster=new ImageView(this);poster.setScaleType(ImageView.ScaleType.CENTER_CROP);poster.setBackground(rounded(surface));poster.setClipToOutline(true);card.addView(poster,new LinearLayout.LayoutParams(dp(width),dp(width*1.5f)));loadPoster(poster,coverUrl(item));TextView name=text(item.optString("title"),12);name.setMaxLines(1);name.setEllipsize(android.text.TextUtils.TruncateAt.END);card.addView(name,new LinearLayout.LayoutParams(dp(width),Math.max(dp(42),Math.round(12*getResources().getDisplayMetrics().scaledDensity*1.3f)+dp(8))));card.setOnClickListener(v->openDetail(item));card.setContentDescription(item.optString("title"));card.setFocusable(true);LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(dp(width),-2);params.rightMargin=dp(8);rail.addView(card,params);}horizontal.addView(rail);section.addView(horizontal);body.addView(section);}

    private class Posters extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        final List<JSONObject> items;final boolean landscapeCards;final int columns;Posters(List<JSONObject> value,boolean landscapeCards,int columns){this.landscapeCards=landscapeCards;this.columns=columns;items=new ArrayList<>(value);setHasStableIds(false);if(route.equals("Discover")){List<JSONObject> latest=new ArrayList<>(items);Collections.sort(latest,(a,b)->b.optString("releaseDate").compareTo(a.optString("releaseDate")));heroSlides=new ArrayList<>(latest.subList(0,Math.min(100,latest.size())));Collections.shuffle(heroSlides);for(int n=0;n<heroSlides.size();n++)if(!bannerUrl(heroSlides.get(n)).isEmpty()){Collections.swap(heroSlides,0,n);break;}heroIndex=0;}}
        @Override public int getItemViewType(int position){return route.equals("Discover")&&position==0?1:0;}
        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent,int type){if(type==1){heroHeader=new HeroHeader();return new RecyclerView.ViewHolder(heroHeader){};}LinearLayout card=column();card.setPadding(dp(2),dp(2),dp(2),dp(2));card.setFocusable(true);card.setClickable(true);accessibleFocus(card);card.setBackground(rounded(Color.TRANSPARENT));int available=parent.getWidth()>0?parent.getWidth():dp(getResources().getConfiguration().screenWidthDp);int imageWidth=Math.max(dp(72),(available-parent.getPaddingLeft()-parent.getPaddingRight())/columns-dp(12));int imageHeight=Math.round(imageWidth*1.5f);RecyclerView.LayoutParams lp=new RecyclerView.LayoutParams(-1,imageHeight+captionHeight()+dp(4));lp.setMargins(dp(4),dp(4),dp(4),dp(8));card.setLayoutParams(lp);ImageView cover=new ImageView(PhoneActivity.this);cover.setScaleType(ImageView.ScaleType.CENTER_CROP);cover.setBackground(rounded(surface));cover.setClipToOutline(true);card.addView(cover,new LinearLayout.LayoutParams(-1,imageHeight));TextView title=text("",12);title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);card.addView(title,new LinearLayout.LayoutParams(-1,captionHeight()));return new Poster(card,cover,title);}
        @Override public void onBindViewHolder(RecyclerView.ViewHolder raw,int position){if(getItemViewType(position)==1){((HeroHeader)raw.itemView).update();return;}Poster holder=(Poster)raw;JSONObject item=items.get(position-(route.equals("Discover")?1:0));holder.title.setText((selected.contains(item.optString("subjectId"))?"✓ ":"")+item.optString("title"));holder.itemView.setSelected(selected.contains(item.optString("subjectId")));holder.itemView.setContentDescription(item.optString("title")+(selectionMode?(selected.contains(item.optString("subjectId"))?", selected":", not selected"):""));loadPoster(holder.cover,coverUrl(item));holder.itemView.setOnClickListener(v->{if(selectionMode){String id=item.optString("subjectId");if(!selected.add(id))selected.remove(id);if(selectionRefresh!=null)selectionRefresh.run();int bound=holder.getBindingAdapterPosition();if(bound!=RecyclerView.NO_POSITION)notifyItemChanged(bound);}else openDetail(item);});}
        @Override public void onViewRecycled(RecyclerView.ViewHolder raw){if(raw instanceof Poster){Poster holder=(Poster)raw;holder.cover.setTag(null);holder.cover.setImageDrawable(null);}else ((HeroHeader)raw.itemView).stop();}
        @Override public void onViewAttachedToWindow(RecyclerView.ViewHolder holder){if(holder.itemView instanceof HeroHeader)((HeroHeader)holder.itemView).start();}
        @Override public void onViewDetachedFromWindow(RecyclerView.ViewHolder holder){if(holder.itemView instanceof HeroHeader)((HeroHeader)holder.itemView).stop();}
        @Override public int getItemCount(){return items.size()+(route.equals("Discover")?1:0);}
    }
    private class HeroHeader extends LinearLayout {
        final FrameLayout hero;final ImageView art,watermark;final TextView name,metadata,counter;final Button watch;Button pause;boolean rotating=true,attached=false;
        final Runnable advance=new Runnable(){public void run(){if(attached&&rotating&&player==null&&route.equals("Discover")&&!stopped&&!heroSlides.isEmpty()&&SystemClock.elapsedRealtime()-lastRemoteInput>5000){heroIndex=(heroIndex+1)%heroSlides.size();update();}if(attached)ui.postDelayed(this,7000);}};
        HeroHeader(){super(PhoneActivity.this);setOrientation(VERTICAL);setPadding(dp(5),dp(2),dp(5),dp(8));setLayoutParams(new RecyclerView.LayoutParams(-1,dp(255)));
            hero=new FrameLayout(PhoneActivity.this);hero.setBackground(rounded(heroColor));hero.setClipToOutline(true);addView(hero,new LinearLayout.LayoutParams(-1,dp(180)));
            art=new ImageView(PhoneActivity.this);art.setScaleType(ImageView.ScaleType.CENTER_CROP);hero.addView(art,new FrameLayout.LayoutParams(-1,-1));watermark=brandLogo();watermark.setAlpha(.12f);FrameLayout.LayoutParams mark=new FrameLayout.LayoutParams(dp(100),dp(112),Gravity.END|Gravity.CENTER_VERTICAL);mark.rightMargin=dp(45);hero.addView(watermark,mark);
            View shade=new View(PhoneActivity.this);shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{heroColor,heroColor,(heroColor&0xffffff)|0x66000000,0x00000000}));hero.addView(shade,new FrameLayout.LayoutParams(-1,-1));
            LinearLayout copy=column();copy.setPadding(dp(20),dp(15),dp(20),dp(14));FrameLayout.LayoutParams copyLp=new FrameLayout.LayoutParams(-1,-1);hero.addView(copy,copyLp);
            TextView label=text("LATEST MOVIES + TV SHOWS",10);label.setLetterSpacing(.18f);label.setTextColor(accent);copy.addView(label);
            name=text("Ready when you are",24);name.setMaxLines(1);name.setEllipsize(android.text.TextUtils.TruncateAt.END);if(!themeKey.equals("eclipse"))name.setTypeface(null,Typeface.BOLD);copy.addView(name,new LinearLayout.LayoutParams(dp(460),-2));
            metadata=text("",12);metadata.setTextColor(secondary);copy.addView(metadata);View spacer=new View(PhoneActivity.this);copy.addView(spacer,new LinearLayout.LayoutParams(1,0,1));
            LinearLayout footer=row();LinearLayout actions=row();watch=button("▶ Watch now","Watch the featured title",()->featured(true));watch.setTextColor(bg);watch.setBackground(rounded(accent));watch.setOnFocusChangeListener((v,focus)->{v.animate().translationY(focus?-dp(2):0).scaleX(focus?1.035f:1).scaleY(focus?1.035f:1).setDuration(130).start();});addButton(actions,watch);addButton(actions,button("More info","Featured title details",()->featured(false)));addButton(actions,button("My list","Save featured title",()->{if(heroSlides.isEmpty())return;try{boolean saved=library.toggle(heroSlides.get(heroIndex));toast(saved?"Added to My list":"Removed from My list");}catch(Exception error){problem(error);}}));footer.addView(actions,new LinearLayout.LayoutParams(0,-2,1));
            addButton(footer,button("‹","Previous featured title",()->step(-1)));addButton(footer,button("›","Next featured title",()->step(1)));counter=text("",11);counter.setTextColor(secondary);footer.addView(counter);copy.addView(footer);
            TextView heading=text("Find your next favorite",24);if(!themeKey.equals("eclipse"))heading.setTypeface(null,Typeface.BOLD);heading.setPadding(0,dp(10),0,0);addView(heading);TextView sub=text("Browse something brilliant. Make tonight a movie night.",11);sub.setTextColor(secondary);addView(sub);
        }
        void featured(boolean play){if(!heroSlides.isEmpty())openDetail(heroSlides.get(heroIndex),play);}
        void step(int delta){lastRemoteInput=SystemClock.elapsedRealtime();if(heroSlides.isEmpty())return;heroIndex=(heroIndex+delta+heroSlides.size())%heroSlides.size();update();}
        void start(){attached=true;ui.removeCallbacks(advance);ui.postDelayed(advance,7000);}
        void stop(){attached=false;ui.removeCallbacks(advance);art.setTag(null);}
        void update(){if(heroSlides.isEmpty())return;JSONObject slide=heroSlides.get(heroIndex);name.setText(slide.optString("title"));String date=slide.optString("releaseDate");metadata.setText((date.length()>=4?date.substring(0,4):"")+"  ·  "+(slide.optInt("subjectType")==2?"TV show":"Movie")+"  ·  IMDb "+slide.optString("imdbRatingValue","—"));counter.setText((heroIndex+1)+" / "+heroSlides.size());String banner=bannerUrl(slide),url=banner.isEmpty()?coverUrl(slide):banner;watermark.setVisibility(View.VISIBLE);art.setScaleType(ImageView.ScaleType.CENTER_CROP);loadImage(art,url,lowMemoryDevice?640:1280);}
    }
    private JSONArray verifiedBanners;
    private JSONArray verifiedBanners(){if(verifiedBanners==null){try{verifiedBanners=new JSONArray(Utf8Json.decode(Api.read(getAssets().open("verified-banners.json"),128000)));}catch(Exception ignored){verifiedBanners=new JSONArray();}}return verifiedBanners;}
    private String bannerUrl(JSONObject item){
        try{JSONArray verified=verifiedBanners();for(int i=0;i<verified.length();i++){JSONObject record=verified.getJSONObject(i);JSONArray ids=record.getJSONArray("subjectIds"),titles=record.getJSONArray("titles");boolean sameId=false,sameTitle=false;for(int j=0;j<ids.length();j++)if(ids.getString(j).equals(item.optString("subjectId")))sameId=true;for(int j=0;j<titles.length();j++)if(titles.getString(j).equals(item.optString("title")))sameTitle=true;if(sameId&&sameTitle&&item.optString("releaseDate").startsWith(record.getString("year"))&&item.optInt("subjectType")==record.getInt("subjectType"))return record.getString("url");}}catch(Exception ignored){}
        for(String key:new String[]{"stills","banner","backdrop"}){Object value=item.opt(key);JSONArray candidates=value instanceof JSONArray?(JSONArray)value:new JSONArray().put(value);for(int i=0;i<candidates.length();i++){JSONObject candidate=candidates.optJSONObject(i);if(candidate==null)continue;double width=candidate.optDouble("width"),height=candidate.optDouble("height");if(width>=640&&height>=320&&Double.isFinite(width)&&Double.isFinite(height)&&width/height>=1.45&&width/height<=3.2&&(!candidate.has("subjectId")||candidate.optString("subjectId").equals(item.optString("subjectId"))))return candidate.optString("url");}}return "";
    }

    private static class Poster extends RecyclerView.ViewHolder {final ImageView cover;final TextView title;Poster(View view,ImageView cover,TextView title){super(view);this.cover=cover;this.title=title;}}
    private String coverUrl(JSONObject item){Object cover=item.opt("cover");if(cover instanceof JSONObject)return ((JSONObject)cover).optString("url");return cover instanceof String?(String)cover:"";}
    private void loadPoster(ImageView view,String url){loadImage(view,url,360);}
    private void loadImage(ImageView view,String url,int requestedWidth){
        if(artworkLoader==null)artworkLoader=new ArtworkLoader(ui,bitmapCache,this::fetchArtwork,new ArtworkFallback(panel,secondary),(ThreadPoolExecutor)images);
        final java.lang.ref.WeakReference<ImageView> target=new java.lang.ref.WeakReference<>(view);
        artworkLoader.load(view,url,requestedWidth,()->{ImageView image=target.get();if(image!=null&&heroHeader!=null&&image==heroHeader.art)heroHeader.watermark.setVisibility(View.GONE);});
    }
    private Bitmap fetchArtwork(String url,int width)throws Exception{
        String resized=Api.artwork(url,width);byte[] cached=uiCache==null?null:uiCache.readArtwork(resized);
        if(cached!=null){Bitmap image=decodeArtwork(cached,width);if(image!=null)return image;uiCache.removeArtwork(resized);}
        byte[] bytes=api.artworkBytes(resized,UiCache.MAX_ARTWORK_BYTES);Bitmap image=decodeArtwork(bytes,width);
        if(image==null)throw new IOException("Artwork unavailable");
        if(uiCache!=null)uiCache.writeArtwork(resized,bytes);return image;
    }
    private Bitmap decodeArtwork(byte[] bytes,int width){
        if(bytes==null||bytes.length==0)return null;BitmapFactory.Options size=new BitmapFactory.Options();size.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,size);
        if(size.outWidth<=0||size.outHeight<=0||size.outWidth>16384||size.outHeight>16384)return null;
        int sample=1;while(size.outWidth/sample>Math.max(640,width)||size.outHeight/sample>1440)sample*=2;
        BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=sample;options.inPreferredConfig=Bitmap.Config.RGB_565;return BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
    }

    private void searchScreen(){
        LinearLayout bar=row();bar.setPadding(dp(4),dp(6),dp(8),dp(6));ImageButton back=new ImageButton(this);back.setImageDrawable(new NavIcon("Back",ink,dp(22)));back.setBackgroundColor(Color.TRANSPARENT);back.setContentDescription("Back to "+searchOrigin);accessibleFocus(back);back.setOnClickListener(v->browse(searchOrigin));bar.addView(back,new LinearLayout.LayoutParams(dp(48),dp(48)));
        LinearLayout box=row();box.setBackground(rounded(0xff242529));box.setPadding(dp(12),0,0,0);ImageView glass=new ImageView(this);glass.setImageDrawable(new NavIcon("Search",secondary,dp(17)));glass.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);box.addView(glass,new LinearLayout.LayoutParams(dp(20),dp(48)));
        AutoCompleteTextView input=new AutoCompleteTextView(this);searchInput=input;input.setSingleLine(true);input.setTextColor(ink);input.setTextSize(14);input.setBackgroundColor(Color.TRANSPARENT);input.setPadding(dp(8),0,0,0);input.setHint("Search movies and TV shows");input.setHintTextColor(secondary);input.setThreshold(1);input.setText(query);input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);box.addView(input,new LinearLayout.LayoutParams(0,dp(48),1));
        Button clear=button("×","Clear search",()->{input.setText("");input.requestFocus();((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(input,InputMethodManager.SHOW_IMPLICIT);});clear.setTextSize(22);clear.setBackgroundColor(Color.TRANSPARENT);clear.setVisibility(query.isEmpty()?View.GONE:View.VISIBLE);box.addView(clear,new LinearLayout.LayoutParams(dp(44),dp(48)));bar.addView(box,new LinearLayout.LayoutParams(0,dp(48),1));Button submit=button("Search","Submit search",()->runSearch(input.getText().toString()));submit.setBackgroundColor(Color.TRANSPARENT);submit.setTextColor(accent);submit.setPadding(dp(8),0,dp(4),0);bar.addView(submit,new LinearLayout.LayoutParams(Math.max(dp(64),(int)Math.ceil(submit.getPaint().measureText("Search"))+dp(16)),dp(48)));content.addView(bar);LinearLayout results=column();content.addView(results,new LinearLayout.LayoutParams(-1,0,1));content=results;
        input.setOnEditorActionListener((v,action,event)->{if(action==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH||event!=null&&event.getKeyCode()==KeyEvent.KEYCODE_ENTER&&event.getAction()==KeyEvent.ACTION_DOWN){runSearch(input.getText().toString());return true;}return false;});
        input.addTextChangedListener(new TextWatcher(){Runnable pending;public void beforeTextChanged(CharSequence value,int start,int count,int after){}public void afterTextChanged(Editable value){}public void onTextChanged(CharSequence value,int start,int before,int count){
            if(pending!=null)ui.removeCallbacks(pending);String typed=value.toString();clear.setVisibility(typed.isEmpty()?View.GONE:View.VISIBLE);generation++;activeBrowseKey=null;grid=null;visibleTitles=Collections.emptyList();if(typed.trim().isEmpty()){clearSearchResults();return;}final int request=generation;renderSearchSuggestions(typed,Collections.emptyList());pending=()->{if(request!=generation||!input.isAttachedToWindow())return;work(()->api.suggest(typed),suggestions->{if(request==generation&&input.getText().toString().equals(typed))renderSearchSuggestions(typed,suggestions);},ignored->{});};ui.postDelayed(pending,220);
        }});
        if(query.isEmpty()){searchHint();input.requestFocus();ui.postDelayed(()->{if(route.equals("Search")&&input.isAttachedToWindow()&&input.hasFocus())((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(input,InputMethodManager.SHOW_IMPLICIT);},150);}else{
            BrowseState saved=browseStates.get(browseKey());if(saved!=null)restoreBrowseState(saved,saved.items);else{final String committed=query;final int owner=generation;ui.post(()->{if(owner==generation&&route.equals("Search")&&subject==null)runSearch(committed);});}input.clearFocus();content.setFocusableInTouchMode(true);content.requestFocus();
        }
    }
    private List<String> recentSearches(){List<String> rows=new ArrayList<>();JSONArray values=library.data.optJSONArray("recentSearches");if(values!=null)for(int i=0;i<Math.min(RecentSearches.LIMIT,values.length());i++){String value=RecentSearches.clean(values.optString(i));if(!value.isEmpty())rows.add(value);}return rows;}
    private void rememberSearch(String keyword){if(!library.settings().optBoolean("saveRecentSearches",true))return;try{library.data.put("recentSearches",new JSONArray(RecentSearches.add(recentSearches(),keyword)));library.save();}catch(Exception error){problem(error);}}
    private void clearRecentSearches(){library.data.remove("recentSearches");library.save();if(route.equals("Search")&&subject==null&&query.isEmpty())searchHint();}
    private void clearSearchResults(){String previous=query;query="";generation++;((ThreadPoolExecutor)network).getQueue().clear();browseStates.remove("Search:"+previous+"|family-v2:"+(!adultAllowed()));activeBrowseKey=null;grid=null;visibleTitles=Collections.emptyList();searchHint();status.setText("");}
    private void searchChip(ChipFlow flow,String value){TextView chip=text(value,13);chip.setTextColor(ink);chip.setSingleLine(true);chip.setEllipsize(TextUtils.TruncateAt.END);chip.setMaxWidth(dp(280));chip.setGravity(Gravity.CENTER_VERTICAL);chip.setIncludeFontPadding(false);GradientDrawable pill=rounded(0xff26272b);pill.setCornerRadius(dp(20));chip.setBackground(new android.graphics.drawable.InsetDrawable(pill,0,dp(6),0,dp(6)));chip.setPadding(dp(12),0,dp(12),0);chip.setMinimumHeight(dp(44));chip.setContentDescription("Search for "+value);chip.setClickable(true);accessibleFocus(chip);chip.setOnClickListener(v->runSearch(value));flow.addView(chip,new ViewGroup.LayoutParams(-2,dp(44)));}
    private void searchHint(){
        content.removeAllViews();ScrollView scroll=new ScrollView(this);LinearLayout body=column();body.setPadding(dp(12),dp(8),dp(12),dp(24));List<String> recent=recentSearches();if(!recent.isEmpty()){LinearLayout heading=row();TextView label=text("Recent",18);label.setTypeface(null,Typeface.BOLD);heading.addView(label,new LinearLayout.LayoutParams(0,dp(48),1));Button clear=button("Clear","Clear recent searches",this::clearRecentSearches);clear.setTextColor(secondary);clear.setBackgroundColor(Color.TRANSPARENT);clear.setSingleLine(true);heading.addView(clear,new LinearLayout.LayoutParams(Math.max(dp(64),(int)Math.ceil(clear.getPaint().measureText("Clear"))+clear.getPaddingLeft()+clear.getPaddingRight()),dp(48)));body.addView(heading);ChipFlow chips=new ChipFlow(this,dp(8));for(String value:recent)searchChip(chips,value);body.addView(chips,new LinearLayout.LayoutParams(-1,-2));}
        searchDiscovery=column();body.addView(searchDiscovery,new LinearLayout.LayoutParams(-1,-2));scroll.addView(body);content.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
        if(hotSearchFeed!=null&&SystemClock.elapsedRealtime()-hotSearchAt<300000){renderHotSearch();return;}work(api::searchLanding,feed->{if(query.isEmpty()&&searchInput!=null&&searchInput.getText().toString().isEmpty()){hotSearchFeed=feed;hotSearchAt=SystemClock.elapsedRealtime();renderHotSearch();}},ignored->{});
    }
    private void renderHotSearch(){if(searchDiscovery==null||hotSearchFeed==null)return;searchDiscovery.removeAllViews();JSONArray everyone=hotSearchFeed.optJSONArray("everyoneSearch");if(everyone!=null&&everyone.length()>0){TextView label=text("Everyone is searching",18);label.setTypeface(null,Typeface.BOLD);label.setPadding(0,dp(18),0,dp(6));searchDiscovery.addView(label);ChipFlow chips=new ChipFlow(this,dp(8));for(int i=0;i<Math.min(12,everyone.length());i++){JSONObject item=everyone.optJSONObject(i);String value=item==null?"":item.optString("title");if(item!=null&&!contentBlocked(item)&&!value.trim().isEmpty())searchChip(chips,value);}searchDiscovery.addView(chips,new LinearLayout.LayoutParams(-1,-2));}
        JSONArray groups=hotSearchFeed.optJSONArray("hot");if(groups==null||groups.length()==0)return;LinearLayout tabs=row();HorizontalScrollView tabsScroll=new HorizontalScrollView(this);tabsScroll.setHorizontalScrollBarEnabled(false);LinearLayout listing=column();JSONObject selected=null;
        for(int i=0;i<groups.length();i++){JSONObject group=groups.optJSONObject(i);if(group==null)continue;String category=group.optString("category"),name=group.optString("name");if(!category.equalsIgnoreCase("Movie")&&!category.equalsIgnoreCase("TV"))continue;if(name.isEmpty())name=category.equalsIgnoreCase("Movie")?"Hot Movies":"Hot Series";if(selected==null)selected=group;final String identity=category;Button tab=button(name,"Show "+name,()->{hotTab=identity;renderHotSearch();});tab.setBackgroundColor(Color.TRANSPARENT);tab.setTextColor(category.equals(hotTab)||hotTab.isEmpty()&&selected==group?ink:secondary);tab.setTypeface(null,Typeface.BOLD);tabs.addView(tab,new LinearLayout.LayoutParams(-2,dp(48)));if(category.equals(hotTab))selected=group;}
        tabsScroll.addView(tabs);searchDiscovery.addView(tabsScroll);if(selected==null)return;JSONArray items=selected.optJSONArray("items");int shown=0;if(items!=null)for(int i=0;i<items.length()&&shown<12;i++){JSONObject item=items.optJSONObject(i);if(item==null||item.optString("subjectId").isEmpty()||contentBlocked(item))continue;final JSONObject title=item;LinearLayout row=row();row.setPadding(0,dp(8),0,dp(8));ImageView art=new ImageView(this);art.setScaleType(ImageView.ScaleType.CENTER_CROP);art.setBackground(rounded(surface));art.setClipToOutline(true);row.addView(art,new LinearLayout.LayoutParams(dp(70),dp(104)));loadPoster(art,coverUrl(item));LinearLayout text=column();text.setPadding(dp(12),0,0,0);TextView titleText=text((++shown)+"   "+item.optString("title"),15);titleText.setTypeface(null,Typeface.BOLD);titleText.setMaxLines(2);titleText.setEllipsize(TextUtils.TruncateAt.END);text.addView(titleText);TextView genre=text(item.optString("genre"),12);genre.setTextColor(secondary);genre.setMaxLines(1);text.addView(genre);row.addView(text,new LinearLayout.LayoutParams(0,-2,1));row.setContentDescription("Play "+item.optString("title"));row.setClickable(true);accessibleFocus(row);row.setOnClickListener(v->openDetail(title));listing.addView(row);}searchDiscovery.addView(listing);
    }
    private void renderSearchSuggestions(String typed,List<String> values){
        content.removeAllViews();ScrollView scroll=new ScrollView(this);LinearLayout rows=column();LinkedHashSet<String> unique=new LinkedHashSet<>();unique.add(typed.trim());for(String value:values)if(value!=null&&!value.trim().isEmpty()&&unique.size()<20)unique.add(value.trim());for(String value:unique){LinearLayout row=row();row.setPadding(dp(16),0,dp(12),0);ImageView icon=new ImageView(this);icon.setImageDrawable(new NavIcon("Search",secondary,dp(18)));row.addView(icon,new LinearLayout.LayoutParams(dp(24),dp(52)));TextView label=text(value,15);label.setSingleLine(true);label.setEllipsize(TextUtils.TruncateAt.END);label.setIncludeFontPadding(false);label.setGravity(Gravity.CENTER_VERTICAL);label.setPadding(dp(10),0,dp(10),0);row.addView(label,new LinearLayout.LayoutParams(0,dp(52),1));TextView arrow=text("↖",18);arrow.setTextColor(secondary);row.addView(arrow,new LinearLayout.LayoutParams(dp(24),dp(52)));row.setContentDescription("Search for "+value);row.setClickable(true);accessibleFocus(row);row.setOnClickListener(v->runSearch(value));rows.addView(row,new LinearLayout.LayoutParams(-1,dp(52)));}scroll.addView(rows);content.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
    }
    private void runSearch(String value){final String keyword=RecentSearches.clean(value);if(keyword.isEmpty()){clearSearchResults();return;}saveBrowseState();if(searchInput!=null&&searchInput.isAttachedToWindow()&&!keyword.equals(searchInput.getText().toString())){searchInput.setText(keyword);searchInput.setSelection(keyword.length());}query=keyword;rememberSearch(keyword);activeBrowseKey=null;grid=null;generation++;((ThreadPoolExecutor)network).getQueue().clear();((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);status.setText("Searching…");work(()->api.search(keyword),items->{List<JSONObject> safe=allowedTitles(items);showTitles(safe,false);status.setText(safe.size()+" search results");},error->{status.setText("Search failed. Try again.");content.removeAllViews();TextView note=text("Couldn't load results. Check your connection and retry.",15);note.setTextColor(secondary);note.setPadding(dp(16),dp(20),dp(16),dp(12));content.addView(note);Button retry=button("Retry","Retry search",()->{if(route.equals("Search")&&subject==null&&query.equals(keyword))runSearch(keyword);});LinearLayout.LayoutParams retryLp=new LinearLayout.LayoutParams(-2,dp(48));retryLp.leftMargin=dp(16);content.addView(retry,retryLp);});}
    private void filterDialog(){
        try{
            JSONObject groups=new JSONObject(Utf8Json.decode(Api.read(getAssets().open("catalogue-filters.json"),512000))).getJSONObject(route.equals("Movies")?"movies":"series");groups.put("rate",new JSONArray().put(new JSONObject().put("value","All").put("label","Any rating")).put(new JSONObject().put("value","6").put("label","6+")).put(new JSONObject().put("value","7").put("label","7+")).put(new JSONObject().put("value","8").put("label","8+")).put(new JSONObject().put("value","9").put("label","9+")));
            JSONObject draft=new JSONObject(filters.toString());LinearLayout choices=column();String selectedRoute=route;String[] fields={"genre","year","country","classify","sort","rate"},labels={"Genre","Year","Country","Audio / edition","Sort","Minimum rating"};
            for(int index=0;index<fields.length;index++){
                String field=fields[index],label=labels[index];JSONArray options=groups.optJSONArray(field);if(options==null||options.length()==0)continue;List<String> names=new ArrayList<>();for(int j=0;j<options.length();j++)names.add(options.getJSONObject(j).optString("label"));
                LinearLayout entry=row();entry.setPadding(dp(12),0,dp(10),0);TextView fieldLabel=text(label,13);fieldLabel.setTextColor(secondary);entry.addView(fieldLabel,new LinearLayout.LayoutParams(0,-2,1));TextView value=text("",14);value.setGravity(Gravity.END);value.setMaxLines(1);value.setEllipsize(TextUtils.TruncateAt.END);entry.addView(value,new LinearLayout.LayoutParams(0,-2,1));TextView arrow=text("\u203A",22);arrow.setTextColor(secondary);arrow.setGravity(Gravity.END);entry.addView(arrow,new LinearLayout.LayoutParams(dp(24),-2));
                Runnable refresh=()->{String current=filterValue(draft,field);int selected=0;for(int j=0;j<options.length();j++)if(options.optJSONObject(j)!=null&&current.equals(options.optJSONObject(j).optString("value"))){selected=j;break;}value.setText(names.get(selected));entry.setContentDescription(label+", "+names.get(selected));};refresh.run();entry.setClickable(true);accessibleFocus(entry);entry.setOnClickListener(v->{String current=filterValue(draft,field);int selected=0;for(int j=0;j<options.length();j++)if(options.optJSONObject(j)!=null&&current.equals(options.optJSONObject(j).optString("value"))){selected=j;break;}choiceSheet(label,names,selected,which->{try{String chosen=options.getJSONObject(which).getString("value");if(chosen.equals("All")||chosen.isEmpty())draft.remove(field);else if(field.equals("rate"))draft.put(field,new JSONArray().put(chosen).put("10"));else draft.put(field,chosen);refresh.run();}catch(Exception error){problem(error);}});});choices.addView(entry,new LinearLayout.LayoutParams(-1,dp(50)));
            }
            final Dialog[] outer={null};LinearLayout footer=row();footer.setPadding(0,dp(12),0,0);Button reset=button("Reset","Reset catalogue filters",()->{outer[0].dismiss();filters=new JSONObject();browse(selectedRoute);});reset.setTextColor(secondary);reset.setBackgroundColor(Color.TRANSPARENT);footer.addView(reset,new LinearLayout.LayoutParams(dp(88),dp(48)));Button apply=button("Apply filters","Apply catalogue filters",()->{outer[0].dismiss();filters=draft;browse(selectedRoute);});apply.setBackground(rounded(accent));apply.setTextColor(bg);apply.setTypeface(null,Typeface.BOLD);LinearLayout.LayoutParams applyLp=new LinearLayout.LayoutParams(0,dp(48),1);applyLp.leftMargin=dp(10);footer.addView(apply,applyLp);outer[0]=showSheet("Catalogue filters",choices,footer);
        }catch(Exception error){problem(error);}
    }
    private String filterValue(JSONObject draft,String field){Object value=draft.opt(field);if(value instanceof JSONArray)return ((JSONArray)value).optString(0,"All");return value instanceof String?(String)value:"All";}


    private void resetContentMode()throws Exception{
        generation++;((ThreadPoolExecutor)network).getQueue().clear();((ThreadPoolExecutor)detailWork).getQueue().clear();Api previous=api;uiCache=new UiCache(this,lowMemoryDevice,!adultAllowed());api=new Api(library.data.getString("identity"),uiCache,new GuestSession(this,library.data.getString("identity")));api.setFamilyMode(!adultAllowed());previous.close();browseStates.clear();catalogueCache.clear();cacheTimes.clear();hotSearchFeed=null;hotSearchAt=0;
    }
    // The native catalogue is unrestricted. Ignore legacy family-toggle preferences after upgrade.
    private boolean adultAllowed(){return true;}
    private boolean contentBlocked(JSONObject item){return !adultAllowed()&&AdultContentPolicy.markedAdult(item);}
    private List<JSONObject> allowedTitles(List<JSONObject> values){List<JSONObject> safe=new ArrayList<>();for(JSONObject item:values)if(!contentBlocked(item))safe.add(item);return safe;}
    private void openDetail(JSONObject item){openDetail(item,true);}
    private void openDetail(JSONObject item,boolean autoPlay){openDetail(item,autoPlay,null);}
    private void openDetail(JSONObject item,boolean autoPlay,TitleLink link){
        pendingTitleLink=link;
        if(contentBlocked(item)){toast("18+ content is disabled in Settings.");return;}
        saveBrowseState();setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);releasePlayer();generation++;
        watchRecommendations.clear();recommendationsTitle="";recommendationTicket=null;recommendationsLoading=false;recommendationsFailed=false;
        if(subject==null||!subject.optString("subjectId").equals(item.optString("subjectId"))){season=0;episode=0;resumeSelectionPending=true;watchSeason=-1;}
        ((ThreadPoolExecutor)network).getQueue().clear();subject=item;currentAudio=item;detailResolved=false;appShell("Watch");
        JSONObject cached=api.cachedDetail(item.optString("subjectId"));
        if(link==null&&autoPlay&&item.optInt("subjectType")==1){subject=cached!=null?cached:item;playSelection(subject,0,0,false);playbackNeedsDetail=cached==null;return;}
        if(cached!=null){resolvedDetail(cached,autoPlay);return;}
        JSONObject display=api.cachedDisplayDetail(item.optString("subjectId"));
        if(display!=null){subject=display;detailResolved=true;readSeasons();restoreSavedEpisodeOnce(false);if(autoPlay)renderWatchLoading();else renderWatchPreviewState(2);status.setText("");}else{renderWatchLoading();status.setText("");}
        ((ThreadPoolExecutor)detailWork).getQueue().clear();
        workOn(detailWork,()->api.detail(item),detail->resolvedDetail(detail,autoPlay),error->{if(display==null||pendingTitleLink!=null){if(autoPlay)dropFailedFeature();renderWatchPreview(true);problem(error);}else if(!autoPlay)renderWatchPreviewState(2);});
    }

    private void resolvedDetail(JSONObject detail,boolean autoPlay){
        if(contentBlocked(detail)){toast("18+ content is disabled in Settings.");browse(route);return;}
        // Refresh metadata without moving someone already reading the same title.
        ScrollView previous=detailResolved&&subject!=null&&subject.optString("subjectId").equals(detail.optString("subjectId"))&&content.getChildCount()==1&&content.getChildAt(0) instanceof ScrollView?(ScrollView)content.getChildAt(0):null;
        final int previousY=previous==null?0:previous.getScrollY();
        subject=detail;detailResolved=true;readSeasons();
        if(pendingTitleLink!=null){
            TitleLink link=pendingTitleLink;pendingTitleLink=null;resumeSelectionPending=false;
            int[] target=link.subjectId.equals(detail.optString("subjectId"))?link.selection(seasons,detail.optInt("subjectType")==2):null;
            if(target==null){renderWatchPreviewState(2);status.setText("The linked season or episode is not available.");toast("The linked season or episode is not available.");return;}
            season=target[0];episode=target[1];watchSeason=season;
        }else restoreSavedEpisodeOnce(true);
        if(!autoPlay)renderWatchPreviewState(2);status.setText("");
        if(autoPlay){playSelection(subject,season,episode,false);return;}
        if(previous!=null&&content.getChildCount()==1&&content.getChildAt(0) instanceof ScrollView){
            final ScrollView refreshed=(ScrollView)content.getChildAt(0);final LinearLayout owner=content;final int request=generation;final String identity=detail.optString("subjectId");
            refreshed.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener(){public boolean onPreDraw(){
                if(refreshed.getViewTreeObserver().isAlive())refreshed.getViewTreeObserver().removeOnPreDrawListener(this);
                if(!isFinishing()&&!isDestroyed()&&request==generation&&content==owner&&owner.getChildCount()==1&&owner.getChildAt(0)==refreshed&&subject!=null&&identity.equals(subject.optString("subjectId"))&&player==null)refreshed.scrollTo(0,previousY);
                return true;
            }});
        }
        if(api.getClass()!=Api.class)return; // Test/provider adapters own their own preparation policy.
        final JSONObject selected=subject;final int se=season,ep=episode;
        work(()->{api.prefetchPlayback(selected,se,ep,lowMemoryDevice?720:1080);return true;},ignored->{},ignored->{});
    }
    private void restoreSavedEpisodeOnce(boolean fresh){if(resumeSelectionPending){resumeSeriesSelection();if(fresh)resumeSelectionPending=false;}}
    private boolean resumeSeriesSelection(){
        if(subject.optInt("subjectType")!=2)return false;
        JSONObject history=library.data.optJSONObject("history");long latest=-1;int selectedSeason=season,selectedEpisode=episode;
        Iterator<String> keys=history.keys();while(keys.hasNext()){
            JSONObject item=history.optJSONObject(keys.next());if(item==null||item.optBoolean("completed")||item.optLong("position")<1000)continue;
            JSONObject title=item.optJSONObject("subject");int se=item.optInt("season"),ep=item.optInt("episode");
            if(title!=null&&title.optString("subjectId").equals(subject.optString("subjectId"))&&seasons.containsKey(se)&&contains(seasons.get(se),ep)&&item.optLong("updated")>latest){latest=item.optLong("updated");selectedSeason=se;selectedEpisode=ep;}
        }season=selectedSeason;episode=selectedEpisode;return latest>=0;
    }
    private void readSeasons(){seasons.clear();JSONArray rows=subject.optJSONArray("seasons");if(subject.optInt("subjectType")==2&&rows!=null)for(int i=0;i<rows.length();i++){JSONObject row=rows.optJSONObject(i);if(row==null||row.optInt("se")<=0)continue;int[] numbers=Policies.episodes(row.optString("allEp"),row.optInt("maxEp"));if(numbers.length>0)seasons.put(row.optInt("se"),numbers);}
        if(seasons.isEmpty()){season=0;episode=0;}else if(!seasons.containsKey(season)){season=seasons.firstKey();episode=seasons.get(season)[0];}else if(!contains(seasons.get(season),episode))episode=seasons.get(season)[0];}
    private static boolean contains(int[] values,int target){for(int value:values)if(value==target)return true;return false;}
    private void renderDetail(){renderDetail(true);}
    private void renderDetail(boolean ready){
        content.removeAllViews();if(ready)readSeasons();if(titleLabel!=null)titleLabel.setText(subject.optString("title"));ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);LinearLayout body=column();body.setPadding(dp(16),dp(10),dp(16),dp(24));LinearLayout hero=row();hero.setGravity(Gravity.TOP);ImageView poster=new ImageView(this);poster.setScaleType(ImageView.ScaleType.CENTER_CROP);poster.setBackground(rounded(surface));poster.setClipToOutline(true);hero.addView(poster,new LinearLayout.LayoutParams(dp(112),dp(168)));loadPoster(poster,coverUrl(subject));LinearLayout info=column();info.setPadding(dp(16),0,0,0);TextView name=text(subject.optString("title"),24);name.setTypeface(null,Typeface.BOLD);name.setMaxLines(largeText()?Integer.MAX_VALUE:3);name.setEllipsize(largeText()?null:TextUtils.TruncateAt.END);info.addView(name);String date=subject.optString("releaseDate");String year=date.length()>=4?date.substring(0,4):date;TextView metadata=text(year+"  \u00B7  IMDb "+subject.optString("imdbRatingValue","\u2014"),12);metadata.setTextColor(secondary);info.addView(metadata);TextView genre=text(subject.optString("genre"),12);genre.setTextColor(secondary);genre.setMaxLines(3);info.addView(genre);Button bookmark=button(library.contains(subject)?"\u2713  My list":"+  My list","Toggle saved title",()->{try{library.toggle(subject);renderDetail(detailResolved);}catch(Exception e){problem(e);}});bookmark.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);bookmark.setBackgroundColor(Color.TRANSPARENT);bookmark.setPadding(0,0,0,0);bookmark.setTextColor(accent);info.addView(bookmark,new LinearLayout.LayoutParams(-2,dp(48)));hero.addView(info,new LinearLayout.LayoutParams(0,-2,1));body.addView(hero);
        boolean stackActions=largeText()||getResources().getConfiguration().screenWidthDp<360;LinearLayout actions=stackActions?column():row();actions.setPadding(0,dp(16),0,dp(16));Button watch=button("\u25B6  Watch now","Watch or resume",()->playSelection(subject,season,episode,false));watch.setEnabled(ready||subject.optInt("subjectType")==1);watch.setBackground(rounded(accent));watch.setTextColor(bg);watch.setTypeface(null,Typeface.BOLD);actions.addView(watch,stackActions?new LinearLayout.LayoutParams(-1,dp(48)):new LinearLayout.LayoutParams(0,dp(48),1));Button download=button("\u21E9  Download","Download selected video",this::requestDownload);download.setEnabled(ready||subject.optInt("subjectType")==1);LinearLayout.LayoutParams downloadLp=new LinearLayout.LayoutParams(stackActions?-1:-2,dp(48));if(stackActions)downloadLp.topMargin=dp(8);else downloadLp.leftMargin=dp(10);actions.addView(download,downloadLp);body.addView(actions);
        String summary=subject.optString("description").trim();if(!summary.isEmpty()){TextView description=text(summary,14);description.setLineSpacing(dp(3),1);body.addView(description);}
        if(ready&&subject.optInt("subjectType")==2){LinearLayout heading=row();heading.setPadding(0,dp(18),0,dp(8));TextView episodesLabel=text("Episodes",20);episodesLabel.setTypeface(null,Typeface.BOLD);episodesLabel.setGravity(Gravity.CENTER_VERTICAL);episodesLabel.setIncludeFontPadding(false);episodesLabel.setPadding(0,0,0,0);heading.addView(episodesLabel,new LinearLayout.LayoutParams(0,dp(48),1));Button selectSeason=button("Season "+season,"Choose season, Season "+season,()->episodeMenu(false));selectSeason.setTextSize(13);selectSeason.setSingleLine(true);selectSeason.setEllipsize(TextUtils.TruncateAt.END);selectSeason.setMaxWidth(dp(144));selectSeason.setIncludeFontPadding(false);selectSeason.setGravity(Gravity.CENTER);selectSeason.setCompoundDrawables(null,null,new NavIcon("ChevronDown",secondary,dp(14)),null);selectSeason.setCompoundDrawablePadding(dp(8));GradientDrawable capsule=rounded(0xff202125);capsule.setCornerRadius(dp(8));capsule.setStroke(dp(1),0xff303238);selectSeason.setBackground(new android.graphics.drawable.InsetDrawable(capsule,0,dp(6),0,dp(6)));selectSeason.setPadding(dp(12),0,dp(12),0);heading.addView(selectSeason,new LinearLayout.LayoutParams(-2,dp(48)));body.addView(heading);if(seasons.containsKey(season)){LinearLayout line=row();HorizontalScrollView episodes=new HorizontalScrollView(this);episodes.setHorizontalScrollBarEnabled(false);for(int number:seasons.get(season)){Button choice=button(Integer.toString(number),"Play episode "+number,()->{episode=number;playSelection(subject,season,episode,false);});choice.setSelected(number==episode);choice.setContentDescription("Play episode "+number+(number==episode?", selected":""));if(number==episode){choice.setTextColor(accent);choice.setBackground(rounded(selectionColor));}LinearLayout.LayoutParams choiceLp=new LinearLayout.LayoutParams(dp(52),dp(48));choiceLp.rightMargin=dp(8);line.addView(choice,choiceLp);}episodes.addView(line);body.addView(episodes);}else body.addView(text("No playable episodes are available yet.",14));}
        scroll.addView(body);content.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
    }


    private boolean landscapePlayer(){return getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;}
    private String preferredAudioLanguage(){String value=library.settings().optString("audioLanguage","");return value.isEmpty()?null:value;}
    // One player instance survives rotation. Only its parent/layout changes.
    private FrameLayout watchVideoFrame(){
        return new FrameLayout(this){
            @Override protected void onMeasure(int widthSpec,int heightSpec){
                int width=View.MeasureSpec.getSize(widthSpec);
                if(!landscapePlayer()&&width>0)heightSpec=View.MeasureSpec.makeMeasureSpec(Math.round(width*9f/16f),View.MeasureSpec.EXACTLY);
                super.onMeasure(widthSpec,heightSpec);
            }
        };
    }
    private void layoutWatchPage(){
        if(playerRoot==null||player==null)return;
        if(playerRoot.getParent() instanceof ViewGroup)((ViewGroup)playerRoot.getParent()).removeView(playerRoot);
        root.removeAllViews();
        if(landscapePlayer()){watchLayout=null;watchInfo=null;root.addView(playerRoot,new FrameLayout.LayoutParams(-1,-1));return;}
        watchLayout=column();root.addView(watchLayout,new FrameLayout.LayoutParams(-1,-1));
        int width=getResources().getDisplayMetrics().widthPixels;
        watchLayout.addView(playerRoot,new LinearLayout.LayoutParams(-1,Math.round(width*9f/16f)));
        watchInfo=new ScrollView(this);watchInfo.setFillViewport(false);watchInfo.setContentDescription("Watch page tools and episodes");watchInfo.addView(watchBody());watchRecommendationScroll(watchInfo);watchLayout.addView(watchInfo,new LinearLayout.LayoutParams(-1,0,1));
    }
    private int watchPreviewState=0;
    private void renderWatchLoading(){renderWatchPreviewState(0);}
    private void renderWatchPreview(boolean retryAvailable){renderWatchPreviewState(retryAvailable?1:0);}
    private void renderWatchPreviewState(int state){
        watchPreviewState=state;
        root.removeAllViews();bottomNav=null;content=column();shell=content;root.addView(content,new FrameLayout.LayoutParams(-1,-1));LinearLayout page=column();
        FrameLayout preview=watchVideoFrame();preview.setBackgroundColor(Color.BLACK);preview.setContentDescription("Video preview");
        if(state==3){
            LinearLayout availability=column();availability.setGravity(Gravity.CENTER);TextView message=text("Coming soon",20);message.setGravity(Gravity.CENTER);message.setContentDescription("Coming soon");availability.addView(message,new LinearLayout.LayoutParams(-1,dp(48)));
            Button recheck=button("Check availability","Check availability",()->playSelection(currentAudio!=null?currentAudio:subject,season,episode,false));availability.addView(recheck,new LinearLayout.LayoutParams(-2,dp(48)));preview.addView(availability,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));
        }else if(state!=0){
            Button retry=button(state==1?"Retry":"Play",state==1?"Retry video loading":"Play selected video",()->{if(pendingTitleLink!=null)openDetail(subject,true,pendingTitleLink);else if(detailResolved||subject.optInt("subjectType")==1)playSelection(currentAudio!=null?currentAudio:subject,season,episode,false);else openDetail(subject,true);});
            preview.addView(retry,new FrameLayout.LayoutParams(dp(96),dp(48),Gravity.CENTER));
        }else{
            ProgressBar pending=new ProgressBar(this);pending.setContentDescription("Loading video");preview.addView(pending,new FrameLayout.LayoutParams(dp(32),dp(32),Gravity.CENTER));
        }
        ImageButton back=new ImageButton(this);back.setImageDrawable(new NavIcon("Back",ink,dp(24)));back.setBackgroundColor(Color.TRANSPARENT);back.setContentDescription("Back to browsing");accessibleFocus(back);back.setOnClickListener(v->leavePlayer());FrameLayout.LayoutParams backLp=new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.TOP|Gravity.START);backLp.setMargins(dp(8),dp(12),0,0);preview.addView(back,backLp);
        page.addView(preview,new LinearLayout.LayoutParams(-1,landscapePlayer()?-1:Math.round(getResources().getDisplayMetrics().widthPixels*9f/16f)));
        ScrollView scroll=new ScrollView(this);watchInfo=scroll;scroll.addView(watchBody());watchRecommendationScroll(scroll);scroll.setVisibility(landscapePlayer()?View.GONE:View.VISIBLE);page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        content.addView(page,new LinearLayout.LayoutParams(-1,-1));
    }
    private LinearLayout watchBody(){
        LinearLayout body=column();body.setPadding(dp(16),dp(14),dp(16),dp(24));

        LinearLayout titleLine=row();TextView title=text(subject.optString("title"),18);title.setTypeface(null,Typeface.BOLD);title.setMaxLines(largeText()?2:1);title.setEllipsize(TextUtils.TruncateAt.END);title.setGravity(Gravity.CENTER_VERTICAL);titleLine.addView(title,new LinearLayout.LayoutParams(0,dp(48),1));
        Button info=button("Info ›","Title information",()->{LinearLayout rows=column();TextView summary=text(subject.optString("description","No description available."),14);summary.setLineSpacing(dp(3),1);rows.addView(summary);showSheet("Title information",rows);});info.setBackgroundColor(Color.TRANSPARENT);info.setTextColor(secondary);titleLine.addView(info,new LinearLayout.LayoutParams(dp(64),dp(48)));body.addView(titleLine);
        String date=subject.optString("releaseDate");List<String> metadata=new ArrayList<>();String rating=subject.optString("imdbRatingValue");if(!rating.isEmpty())metadata.add("★ "+rating);if(!date.isEmpty())metadata.add(date.length()>=4?date.substring(0,4):date);String country=subject.optString("countryName",subject.optString("country"));if(!country.isEmpty())metadata.add(country);String genre=subject.optString("genre");if(!genre.isEmpty())metadata.add(genre);TextView meta=text(TextUtils.join(" | ",metadata),12);meta.setTextColor(secondary);body.addView(meta);
        HorizontalScrollView toolScroll=new HorizontalScrollView(this);toolScroll.setHorizontalScrollBarEnabled(false);LinearLayout tools=row();tools.setPadding(0,dp(8),0,dp(12));
        watchChip(tools,library.contains(subject)?"Added to list":"Add to list","Toggle saved title","My list",()->{try{library.toggle(subject);refreshWatchInfo();}catch(Exception e){problem(e);}});
        watchChip(tools,"Share","Share title","Share",this::shareTitle);
        if(!offline())watchChip(tools,"Download","Download selected video","Download",this::requestDownload);
        if(!offline()&&subject.optInt("subjectType")==2)watchChip(tools,PushPreferences.isFollowed(this,subject.optString("subjectId"))?"Following":"Follow show","Episode notifications","My list",()->{PushPreferences.toggleFollow(this,subject.optString("subjectId"),subject.optString("title"));refreshWatchInfo();});
        watchChip(tools,"View downloads","View downloads","Downloads",()->browse("Downloads"));toolScroll.addView(tools);body.addView(toolScroll);
        TextView resources=text("Resources",18);resources.setTypeface(null,Typeface.BOLD);resources.setPadding(0,dp(12),0,dp(8));body.addView(resources);
        HorizontalScrollView resourceScroll=new HorizontalScrollView(this);resourceScroll.setHorizontalScrollBarEnabled(false);LinearLayout choices=row();
        watchChip(choices,"Audio","Audio","Volume",this::audioDialog);if(player!=null){watchOption(choices,"Quality","Quality",this::qualityDialog);if(!offline())watchOption(choices,"Subtitles","Subtitles",this::subtitleDialog);watchOption(choices,"More","More",this::playbackOptions);}resourceScroll.addView(choices);body.addView(resourceScroll);
        if(subject.optInt("subjectType")==2&&!seasons.isEmpty()){
            TextView label=text("Episodes",18);label.setTypeface(null,Typeface.BOLD);label.setPadding(0,dp(12),0,dp(4));body.addView(label);
            LinearLayout episodeLine=row();episodeLine.setGravity(Gravity.CENTER_VERTICAL);
            int shown=seasons.containsKey(watchSeason)?watchSeason:seasons.containsKey(season)?season:seasons.firstKey();
            watchOption(episodeLine,"Season "+shown,"Choose season",()->{List<Integer> numbers=new ArrayList<>(seasons.keySet());List<String> names=new ArrayList<>();for(int se:numbers)names.add("Season "+se);choiceSheet("Seasons",names,numbers.indexOf(seasons.containsKey(watchSeason)?watchSeason:season),which->{watchSeason=numbers.get(which);refreshWatchInfo();});});
            HorizontalScrollView episodeScroll=new HorizontalScrollView(this);episodeScroll.setHorizontalScrollBarEnabled(false);episodeScroll.setPadding(0,dp(2),0,dp(2));episodeScroll.setClipToPadding(false);episodeScroll.setContentDescription("Episode choices");LinearLayout episodes=row();View selected=null;
            int[] numbers=seasons.get(shown);for(int ep:numbers==null?new int[0]:numbers){final int se=shown;Button pick=watchOption(episodes,Integer.toString(ep),"Play season "+se+" episode "+ep,()->{watchSeason=se;playSelection(currentAudio!=null?currentAudio:subject,se,ep,false);});pick.setMinWidth(dp(48));if(se==season&&ep==episode){pick.setTextColor(accent);watchOptionBackground(pick,selectionColor);selected=pick;}}
            episodeScroll.addView(episodes);episodeLine.addView(episodeScroll,new LinearLayout.LayoutParams(0,dp(52),1));body.addView(episodeLine);
            final View playing=selected;if(playing!=null)episodeScroll.post(()->episodeScroll.scrollTo(Math.max(0,playing.getLeft()-dp(8)),0));
        }
        appendWatchRecommendations(body);
        String description=subject.optString("description").trim();if(!description.isEmpty()){TextView summary=text(description,14);summary.setPadding(0,dp(16),0,0);body.addView(summary);}return body;
    }

    private void loadWatchRecommendations(){
        if(subject==null||offline())return;String id=subject.optString("subjectId");boolean family=!adultAllowed();if(id.isEmpty())return;
        if(!id.equals(recommendationsTitle)||family!=recommendationsFamily){recommendationsTitle=id;recommendationsFamily=family;recommendationTicket=watchRecommendations.begin(id,family);recommendationsLoading=false;recommendationsFailed=false;}
        if(watchRecommendations.nextPage(id,family)==1)loadWatchRecommendationPage();
    }
    private void watchRecommendationScroll(ScrollView scroll){scroll.setOnScrollChangeListener((view,x,y,oldX,oldY)->{if(y>oldY&&scroll.getChildCount()>0&&scroll.getChildAt(0).getHeight()-y-scroll.getHeight()<dp(320))loadWatchRecommendationPage();});}
    private void loadWatchRecommendationPage(){
        if(isFinishing()||isDestroyed()||stopped||subject==null||offline()||recommendationTicket==null||recommendationsLoading)return;final String id=subject.optString("subjectId");final boolean family=!adultAllowed();final int page=watchRecommendations.nextPage(id,family);if(page<1)return;
        final WatchRecommendations.Ticket ticket=recommendationTicket;final Api service=api;recommendationsLoading=true;recommendationsFailed=false;
        try{detailWork.execute(()->{try{WatchRecommendations.Page rows=service.recommendationsPage(id,page);ui.post(()->{
            if(ticket!=recommendationTicket)return;recommendationsLoading=false;if(!watchRecommendationCurrent(ticket,service,id,family))return;
            try{if(watchRecommendations.accept(ticket,rows)&&!landscapePlayer())refreshWatchInfo();}catch(Exception ignored){}
        });}catch(Exception ignored){ui.post(()->watchRecommendationFailed(ticket,service,id,family));}});}catch(RejectedExecutionException ignored){watchRecommendationFailed(ticket,service,id,family);}
    }
    private boolean watchRecommendationCurrent(WatchRecommendations.Ticket ticket,Api service,String id,boolean family){return ticket==recommendationTicket&&!isFinishing()&&!isDestroyed()&&!stopped&&subject!=null&&service==api&&id.equals(subject.optString("subjectId"))&&family==!adultAllowed();}
    private void watchRecommendationFailed(WatchRecommendations.Ticket ticket,Api service,String id,boolean family){if(ticket!=recommendationTicket)return;recommendationsLoading=false;if(!watchRecommendationCurrent(ticket,service,id,family))return;recommendationsFailed=true;if(!landscapePlayer())refreshWatchInfo();}
    private void appendWatchRecommendations(LinearLayout body){
        if(subject==null||offline())return;try{
            List<JSONObject> rows=watchRecommendations.forTitle(subject.optString("subjectId"),!adultAllowed());if(rows.isEmpty()&&!recommendationsFailed)return;
            TextView heading=text("For you",18);heading.setTypeface(null,Typeface.BOLD);heading.setPadding(0,dp(16),0,dp(10));body.addView(heading);
            int columns=largeText()?2:3;int width=Math.max(72,(getResources().getConfiguration().screenWidthDp-32-(columns-1)*8)/columns);LinearLayout line=null;int index=0;
            for(JSONObject item:rows){if(contentBlocked(item))continue;if(index++%columns==0){line=row();body.addView(line);}LinearLayout card=column();card.setClickable(true);accessibleFocus(card);card.setContentDescription("Play recommended "+item.optString("title"));
                ImageView poster=new ImageView(this);poster.setScaleType(ImageView.ScaleType.CENTER_CROP);poster.setBackground(rounded(surface));poster.setClipToOutline(true);card.addView(poster,new LinearLayout.LayoutParams(dp(width),dp(width*1.5f)));loadImage(poster,coverUrl(item),Math.min(240,dp(width)));
                TextView label=text(item.optString("title"),12);label.setMaxLines(2);label.setEllipsize(TextUtils.TruncateAt.END);label.setPadding(0,dp(6),0,0);card.addView(label,new LinearLayout.LayoutParams(dp(width),Math.max(dp(48),Math.round(24*getResources().getDisplayMetrics().scaledDensity*1.3f)+dp(8))));card.setOnClickListener(v->openDetail(item,true));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(width),-2);lp.rightMargin=index%columns==0?0:dp(8);lp.bottomMargin=dp(8);line.addView(card,lp);
            }
            if(recommendationsFailed){Button retry=button("Try again","Retry recommendations",()->{loadWatchRecommendationPage();});body.addView(retry,new LinearLayout.LayoutParams(-2,dp(48)));}
        }catch(Exception ignored){}
    }
    private Button watchOption(LinearLayout row,String label,String description,Runnable action){Button item=button(label,description,action);item.setTextSize(13);item.setSingleLine(true);item.setIncludeFontPadding(false);item.setGravity(Gravity.CENTER);item.setMinWidth(dp(48));item.setMinimumWidth(dp(48));watchOptionBackground(item,0xff27282c);item.setPadding(dp(12),0,dp(12),0);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(48));lp.rightMargin=dp(8);row.addView(item,lp);return item;}
    private void watchOptionBackground(View item,int color){int left=item.getPaddingLeft(),top=item.getPaddingTop(),right=item.getPaddingRight(),bottom=item.getPaddingBottom();GradientDrawable pill=rounded(color);pill.setCornerRadius(dp(16));item.setBackground(new android.graphics.drawable.InsetDrawable(pill,0,dp(8),0,dp(8)));item.setPadding(left,top,right,bottom);}

    private void watchChip(LinearLayout row,String label,String description,String icon,Runnable action){
        LinearLayout chip=row();chip.setGravity(Gravity.CENTER_VERTICAL);chip.setMinimumWidth(dp(48));GradientDrawable pill=rounded(0xff27282c);pill.setCornerRadius(dp(24));chip.setBackground(new android.graphics.drawable.InsetDrawable(pill,0,dp(8),0,dp(8)));chip.setPadding(dp(12),0,dp(12),0);ImageView glyph=new ImageView(this);glyph.setImageDrawable(new NavIcon(icon,secondary,dp(18)));glyph.setScaleType(ImageView.ScaleType.CENTER);glyph.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);chip.addView(glyph,new LinearLayout.LayoutParams(dp(18),dp(18)));TextView text=text(label,13);text.setPadding(dp(6),0,0,0);text.setSingleLine(true);text.setIncludeFontPadding(false);text.setGravity(Gravity.CENTER_VERTICAL);text.setTextColor(secondary);text.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);chip.addView(text,new LinearLayout.LayoutParams(-2,-1));chip.setContentDescription(description);chip.setClickable(true);accessibleFocus(chip);chip.setOnClickListener(v->action.run());LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(48));lp.rightMargin=dp(8);row.addView(chip,lp);
    }
    private int watchSeason=-1;
    private void refreshWatchInfo(){if(watchInfo!=null&&watchInfo.getParent()!=null){final ScrollView shown=watchInfo;final String id=subject==null?"":subject.optString("subjectId");int y=shown.getScrollY();shown.removeAllViews();shown.addView(watchBody());shown.post(()->{if(shown==watchInfo&&shown.isAttachedToWindow()&&subject!=null&&id.equals(subject.optString("subjectId"))&&!stopped&&!isDestroyed())shown.scrollTo(0,y);});}else if(subject!=null)renderWatchPreviewState(watchPreviewState);}
    private void shareTitle(){if(subject==null)return;Intent send=new Intent(Intent.ACTION_SEND);send.setType("text/plain");send.putExtra(Intent.EXTRA_TEXT,subject.optString("title")+"\n"+TitleLink.shareUrl(subject.optString("subjectId"),season,episode));startActivity(Intent.createChooser(send,"Share title"));}

    private void openDownloaded(Uri uri,String title){try{releasePlayer();generation++;subject=new JSONObject().put("subjectId","offline:"+uri.toString()).put("subjectType",1).put("title",title).put("description","Downloaded video on this device");currentAudio=subject;season=0;episode=0;seasons.clear();streams=new ArrayList<>();streams.add(new JSONObject().put("resourceLink",uri.toString()).put("resolution",0));streamIndex=0;captions=new ArrayList<>();startStream(library.position(subject,0,0),true,null);}catch(Exception error){problem(error);}}
    private boolean offline(){return subject!=null&&subject.optString("subjectId").startsWith("offline:");}
    private void requestDownload(){if(offline()||subject==null)return;requestDownload(subject,season,episode,720,false);}
    private void requestDownload(JSONObject chosen,int se,int ep,int preferred,boolean fresh){
        if(downloadLookupGeneration==generation){toast("Still finding download choices. Please wait a moment.");return;}downloadLookupGeneration=generation;if(status!=null)status.setText("Finding download qualities...");
        work(()->fresh?api.freshPlayback(chosen,se,ep,preferred):api.playback(chosen,se,ep),sources->{downloadLookupGeneration=-1;List<JSONObject> eligible=new ArrayList<>();List<String> labels=new ArrayList<>();for(JSONObject source:sources)if(!PhoneDownloads.format(source).isEmpty()){eligible.add(source);labels.add(QualityRecovery.label(source.optInt("resolution")));}if(status!=null)status.setText("");if(labels.isEmpty()){toast("No supported single-file download is available for this video. You can still stream it.");return;}choiceSheet("Download quality",labels,-1,which->PhoneDownloads.enqueue(this,chosen,eligible.get(which),se,ep,()->{if(route.equals("Downloads")&&subject==null)browse("Downloads");}));},error->{downloadLookupGeneration=-1;if(status!=null)status.setText("");toast("Download choices could not load. Check your connection and try again.");});
    }

    private void episodeMenu(boolean inPlayer){if(seasons.isEmpty())return;if(inPlayer){showEpisodeDrawer();return;}List<Integer> numbers=new ArrayList<>(seasons.keySet());List<String> names=new ArrayList<>();for(int number:numbers)names.add("Season "+number);choiceSheet("Seasons",names,numbers.indexOf(season),which->{resumeSelectionPending=false;season=numbers.get(which);episode=seasons.get(season)[0];renderDetail();});}
    private void playSelection(JSONObject selection,int requestedSeason,int requestedEpisode,boolean fresh){
        if(contentBlocked(selection)){toast("18+ content is disabled in Settings.");return;}
        resumeSelectionPending=false;releasePlayer();generation++;((ThreadPoolExecutor)network).getQueue().clear();currentAudio=selection;season=requestedSeason;episode=requestedEpisode;
        // Leave a real Back/Watch route available while the first source is fetched.
        appShell("Watch");renderWatchLoading();status.setText("");
        work(()->api.initialPlayback(selection,requestedSeason,requestedEpisode,lowMemoryDevice?720:1080),result->{
            streams=result;streamIndex=0;captions=new ArrayList<>();long resume=fresh?0:library.position(subject,season,episode);startStream(resume,true,null);loadCaptions();
            final ExoPlayer active=player;
            // Other qualities are optional enrichment, never a gate on initial playback.
            refreshQualityMenu(selection,requestedSeason,requestedEpisode,active,0);
        },error->{renderWatchPreview(true);boolean noSources=error instanceof Api.NoSourcesException;if(noSources)dropFailedFeature();if(!noSources)problem(error);recoverFailedWatchMetadata(noSources);loadWatchRecommendations();});
    }
    private void recoverFailedWatchMetadata(boolean noSources){
        if(subject==null||offline())return;final JSONObject displayed=subject;final String id=displayed.optString("subjectId");final Api service=api;
        // Only enrich the same displayed title. Never retry or substitute a source
        // here: verified audio editions remain an explicit user choice.
        workOn(detailWork,()->service.detail(displayed),detail->{
            if(player!=null||(watchPreviewState!=1&&watchPreviewState!=3)||subject==null||service!=api||!id.equals(subject.optString("subjectId"))||!id.equals(detail.optString("subjectId")))return;
            subject=detail;detailResolved=true;readSeasons();refreshWatchInfo();
        },ignored->{});
        if(noSources){final JSONObject selected=currentAudio!=null?currentAudio:displayed;final String audioId=selected.optString("subjectId");
            workOn(detailWork,()->service.detail(selected),detail->{
                if(player!=null||watchPreviewState!=1||subject==null||service!=api||!id.equals(subject.optString("subjectId"))||currentAudio==null||!audioId.equals(currentAudio.optString("subjectId"))||!audioId.equals(detail.optString("subjectId")))return;
                if(TitleAvailability.comingSoon(detail))renderWatchPreviewState(3);
            },ignored->{});
        }
    }
    private boolean sameQualityAudio(JSONObject audio){
        return audio!=null && currentAudio!=null && (audio==currentAudio ||
            (!audio.optString("subjectId").isEmpty() && audio.optString("subjectId").equals(currentAudio.optString("subjectId"))));
    }
    private Runnable pendingQualityRefresh;
    private void cancelQualityRefresh(){
        if(pendingQualityRefresh!=null)ui.removeCallbacks(pendingQualityRefresh);
        pendingQualityRefresh=null;
    }
    private void refreshQualityMenu(JSONObject audio,int se,int ep,ExoPlayer expected,int attempt){
        final Api service=api;
        final int request=generation, recovery=recoveryRequest;
        if(recoveringSource||expected==null||expected!=player||!sameQualityAudio(audio)||season!=se||episode!=ep||offline()||stopped)return;
        work(()->service.playback(audio,se,ep),options->{
            if(recovery!=recoveryRequest||player!=expected||service!=api||!sameQualityAudio(audio)||season!=se||episode!=ep)return;
            mergeAvailableQualities(options,expected);
            boolean retry=options instanceof Api.QualityOptions && ((Api.QualityOptions)options).canRefresh;
            if(retry)scheduleQualityRefresh(audio,se,ep,expected,service,request,recovery,attempt);
        },failure->{
            if(QualityRecovery.transientFailure(failure))scheduleQualityRefresh(audio,se,ep,expected,service,request,recovery,attempt);
        });
    }
    private void scheduleQualityRefresh(JSONObject audio,int se,int ep,ExoPlayer expected,Api service,int request,int recovery,int attempt){
        if(recovery!=recoveryRequest||player!=expected||api!=service||!sameQualityAudio(audio)||season!=se||episode!=ep||generation!=request||stopped)return;
        int best=0;
        for(JSONObject row:streams)best=Math.max(best,row.optInt("resolution"));
        long delay=QualityRecovery.delayMs(attempt,best,true);
        if(delay==0)return;
        cancelQualityRefresh();
        pendingQualityRefresh=()->{
            pendingQualityRefresh=null;
            if(recovery==recoveryRequest&&request==generation&&api==service&&!isFinishing()&&!isDestroyed()&&!recoveringSource)
                refreshQualityMenu(audio,se,ep,expected,attempt+1);
        };
        ui.postDelayed(pendingQualityRefresh,delay);
    }
    private void mergeAvailableQualities(List<JSONObject> available,ExoPlayer expected){
        if(player!=expected||player==null||available.isEmpty()||streams.isEmpty()||streamIndex<0||streamIndex>=streams.size())return;
        JSONObject active=streams.get(streamIndex);List<JSONObject> merged=new ArrayList<>();int activeIndex=-1;
        // Some services use a single asset ID across different resolutions.
        for(JSONObject candidate:available){
            if(candidate.optInt("resolution")==active.optInt("resolution")){
                if(activeIndex<0){activeIndex=merged.size();merged.add(active);}
            }else merged.add(candidate);
        }
        if(activeIndex<0){merged.add(0,active);activeIndex=0;}streams=merged;streamIndex=activeIndex;
    }
    private MediaItem mediaItem(JSONObject source,File subtitle,String language){MediaItem.Builder item=new MediaItem.Builder().setUri(source.optString("resourceLink"));if(subtitle!=null){String mime=subtitle.getName().endsWith(".vtt")?MimeTypes.TEXT_VTT:MimeTypes.APPLICATION_SUBRIP;item.setSubtitleConfigurations(Collections.singletonList(new MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(subtitle)).setMimeType(mime).setLanguage(language).setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()));}return item.build();}
    private void startStream(long position,boolean play,File subtitle){cancelQualityRefresh();recoveryRequest++;recoveringSource=false;lastRecoveryAt=0;captionRequest++;ui.removeCallbacks(hideVolumeHud);if(volumeHud!=null)volumeHud.animate().cancel();volumeHud=null;if(gestureFeedback!=null)gestureFeedback.animate().cancel();gestureFeedback=null;if(playerVolume==null)playerVolume=new PlayerVolume(this);else playerVolume.detach();
        if(player!=null){saveProgress(false);if(mediaSession!=null){mediaSession.release();mediaSession=null;}player.release();player=null;}
        root.removeAllViews();watchLayout=null;watchInfo=null;portraitChrome=null;portraitClock=null;portraitPause=null;playerRoot=watchVideoFrame();playerRoot.setBackgroundColor(Color.BLACK);root.addView(playerRoot,new FrameLayout.LayoutParams(-1,-1));playerRoot.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol||b-t!=ob-ot)updatePlayerDensity();});
        video=new PlayerView(this);video.setUseController(false);installVideoGestures();video.setKeepScreenOn(true);video.setFocusable(false);playerRoot.addView(video,new FrameLayout.LayoutParams(-1,-1));View gestureSurface=new View(this){@Override public boolean onTouchEvent(android.view.MotionEvent event){return false;}};gestureSurface.setContentDescription("Show player controls");gestureSurface.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);gestureSurface.setOnClickListener(v->showControls(false));gestureSurface.setFocusable(false);gestureSurface.setOnTouchListener((v,event)->videoTouch.onTouch(v,event));playerRoot.addView(gestureSurface,new FrameLayout.LayoutParams(-1,-1));
        DefaultHttpDataSource.Factory http=new DefaultHttpDataSource.Factory().setUserAgent(Api.UA).setConnectTimeoutMs(8000).setReadTimeoutMs(10000).setAllowCrossProtocolRedirects(false);
        player=new ExoPlayer.Builder(this).setMediaSourceFactory(new DefaultMediaSourceFactory(new DefaultDataSource.Factory(this,http))).setReleaseTimeoutMs(1000).setHandleAudioBecomingNoisy(true).setLoadControl(new DefaultLoadControl.Builder().setBufferDurationsMs(lowMemoryDevice?5000:8000,lowMemoryDevice?16000:30000,800,1500).setTargetBufferBytes(lowMemoryDevice?8*1024*1024:32*1024*1024).setPrioritizeTimeOverSizeThresholds(false).build()).build();video.setPlayer(player);mediaSession=new MediaSession.Builder(this,player).build();player.setAudioAttributes(new androidx.media3.common.AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true);
        player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setPreferredAudioLanguage(preferredAudioLanguage()).setPreferredTextLanguage(library.settings().optString("subtitleLanguage","en")).setTrackTypeDisabled(C.TRACK_TYPE_TEXT,!library.settings().optBoolean("subtitles",true)).build());
        styleSubtitles(video.getSubtitleView(),library.settings().optInt("subtitleSize",14));
        buffering=new ProgressBar(this);FrameLayout.LayoutParams spinner=new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.CENTER);playerRoot.addView(buffering,spinner);buffering.setVisibility(View.GONE);
        controls=column();controls.setPadding(dp(12),dp(4),dp(12),dp(8));controls.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,new int[]{0xe6101114,0x80101114,0x00101114}));FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);playerRoot.addView(controls,lp);
        LinearLayout now=row();ImageButton back=new ImageButton(this);back.setImageDrawable(new NavIcon("Back",ink,dp(24)));back.setScaleType(ImageView.ScaleType.CENTER);back.setBackgroundColor(Color.TRANSPARENT);back.setPadding(dp(12),dp(12),dp(12),dp(12));back.setContentDescription("Back to browsing");accessibleFocus(back);back.setOnClickListener(v->leavePlayer());now.addView(back,new LinearLayout.LayoutParams(dp(48),dp(48)));TextView caption=text(subject.optString("title")+(season>0?" \u00B7 S"+season+" E"+episode:""),14);caption.setMaxLines(1);caption.setEllipsize(TextUtils.TruncateAt.END);caption.setTypeface(null,Typeface.BOLD);caption.setGravity(Gravity.CENTER_VERTICAL);caption.setIncludeFontPadding(false);caption.setShadowLayer(dp(2),0,dp(1),Color.BLACK);caption.setPadding(dp(4),0,dp(8),0);now.addView(caption,new LinearLayout.LayoutParams(0,dp(48),1));Button full=button("\u26F6","Rotate fullscreen",()->setRequestedOrientation(getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE?android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT:android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE));full.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,22);full.setBackgroundColor(Color.TRANSPARENT);full.setGravity(Gravity.CENTER);full.setIncludeFontPadding(false);now.addView(full,new LinearLayout.LayoutParams(dp(48),dp(48)));playerTopbar=now;playerTopbar.setPadding(dp(8),dp(2),dp(8),dp(2));playerTopbar.setBackgroundColor(Color.TRANSPARENT);playerRoot.addView(playerTopbar,new FrameLayout.LayoutParams(-1,dp(52),Gravity.TOP));
        seek=new SeekBar(this);seek.setMax(10000);seek.setContentDescription("Seek video");seek.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));seek.setThumbTintList(android.content.res.ColorStateList.valueOf(accent));controls.addView(seek,new LinearLayout.LayoutParams(-1,dp(48)));seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar bar){dragging=true;ui.removeCallbacks(hideControls);}public void onProgressChanged(SeekBar bar,int value,boolean user){if(user&&player!=null&&player.getDuration()>0){pendingSeek=player.getDuration()*value/10000;if(!dragging){ui.removeCallbacks(doSeek);ui.post(doSeek);showControls(false);}}}public void onStopTrackingTouch(SeekBar bar){dragging=false;doSeek.run();showControls(false);}});
        seek.setOnKeyListener((v,key,event)->{if(event.getAction()==KeyEvent.ACTION_DOWN&&(key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT)){queueSeek(key==KeyEvent.KEYCODE_DPAD_LEFT?-10000:10000);return true;}return false;});
        LinearLayout transport=row();clock=text("0:00 / 0:00",11);clock.setTextColor(ink);clock.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);clock.setIncludeFontPadding(false);clock.setMaxLines(2);clock.setEllipsize(TextUtils.TruncateAt.END);clock.setPadding(0,0,0,0);LinearLayout.LayoutParams clockLp=new LinearLayout.LayoutParams(0,dp(48),1);transport.addView(clock,clockLp);
        LinearLayout transportCenter=row();transportCenter.setGravity(Gravity.CENTER);Button reverse=button("\u221210","Seek back ten seconds",()->queueSeek(-10000));reverse.setBackgroundColor(Color.TRANSPARENT);reverse.setPadding(0,0,0,0);reverse.setIncludeFontPadding(false);reverse.setGravity(Gravity.CENTER);reverse.setTextSize(12);transportCenter.addView(reverse,new LinearLayout.LayoutParams(dp(48),dp(48)));View firstGap=new View(this);transportCenter.addView(firstGap,new LinearLayout.LayoutParams(dp(4),1));pauseButton=button("\u2161","Play or pause",this::togglePlayback);GradientDrawable playCircle=new GradientDrawable();playCircle.setShape(GradientDrawable.OVAL);playCircle.setColor(0x24ffffff);pauseButton.setBackground(new android.graphics.drawable.InsetDrawable(playCircle,dp(6)));pauseButton.setTextColor(ink);pauseButton.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,22);pauseButton.setPadding(0,0,0,0);pauseButton.setIncludeFontPadding(false);pauseButton.setGravity(Gravity.CENTER);transportCenter.addView(pauseButton,new LinearLayout.LayoutParams(dp(48),dp(48)));View lastGap=new View(this);transportCenter.addView(lastGap,new LinearLayout.LayoutParams(dp(4),1));Button forward=button("+10","Seek forward ten seconds",()->queueSeek(10000));forward.setBackgroundColor(Color.TRANSPARENT);forward.setPadding(0,0,0,0);forward.setIncludeFontPadding(false);forward.setGravity(Gravity.CENTER);forward.setTextSize(12);transportCenter.addView(forward,new LinearLayout.LayoutParams(dp(48),dp(48)));transport.addView(transportCenter,new LinearLayout.LayoutParams(dp(152),dp(48)));
        Button more=button("\u22EF","More playback options",this::playbackOptions);more.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,24);more.setPadding(0,0,0,0);more.setIncludeFontPadding(false);more.setGravity(Gravity.CENTER);more.setBackgroundColor(Color.TRANSPARENT);playerTransport=transport;playerActionRow=column();playerActionRow.addView(transport,new LinearLayout.LayoutParams(-1,dp(48)));controls.addView(playerActionRow,new LinearLayout.LayoutParams(-1,-2));
        playerButtons=row();if(!offline())playerSetting(playerButtons,"Quality",this::qualityDialog);playerSetting(playerButtons,"Audio",this::audioDialog);if(!offline())playerSetting(playerButtons,"Subtitles",this::subtitleDialog);if(subject.optInt("subjectType")==2)playerSetting(playerButtons,"Episodes",this::showEpisodeDrawer);playerButtons.addView(more,new LinearLayout.LayoutParams(dp(48),dp(48)));playerSettingsScroll=new HorizontalScrollView(this);playerSettingsScroll.setHorizontalScrollBarEnabled(false);playerSettingsScroll.setFillViewport(true);playerSettingsScroll.addView(playerButtons,new FrameLayout.LayoutParams(-2,dp(48)));playerActionRow.addView(playerSettingsScroll,new LinearLayout.LayoutParams(-1,dp(48)));
        final ExoPlayer activePlayer=player;final int activeGeneration=generation;player.addListener(new Player.Listener(){@Override public void onRenderedFirstFrame(){
            if(player==activePlayer&&generation==activeGeneration)loadWatchRecommendations();
            if(player!=activePlayer||generation!=activeGeneration||!playbackNeedsDetail||api.getClass()!=Api.class)return;
            playbackNeedsDetail=false;final JSONObject selected=subject;
            work(()->api.detail(selected),detail->{if(player==activePlayer&&subject.optString("subjectId").equals(detail.optString("subjectId"))){if(contentBlocked(detail)){toast("18+ content is disabled in Settings.");leavePlayer();return;}subject=detail;if(currentAudio!=null&&currentAudio.optString("subjectId").equals(detail.optString("subjectId")))currentAudio=detail;readSeasons();refreshWatchInfo();}},ignored->{});
        }
        @Override public void onAudioSessionIdChanged(int id){if(player==activePlayer&&activeGeneration==generation&&playerVolume!=null)playerVolume.attach(id);}
            @Override public void onPlaybackStateChanged(int state){if(player!=activePlayer||activeGeneration!=generation)return;android.util.Log.d("MovieBoxPlayback","state="+state+" requested="+activePlayer.getPlayWhenReady()+" suppression="+activePlayer.getPlaybackSuppressionReason());ui.removeCallbacks(showBuffer);buffering.setVisibility(View.GONE);if(state==Player.STATE_BUFFERING)ui.postDelayed(showBuffer,700);if(state==Player.STATE_ENDED){saveProgress(true);int[] next=nextEpisode();if(next!=null){playSelection(currentAudio,next[0],next[1],true);}else showControls(true);}}
            @Override public void onPlayWhenReadyChanged(boolean ready,int reason){if(player!=activePlayer||activeGeneration!=generation)return;pauseButton.setText(ready?"\u2161":"\u25B6");updatePortraitPause();}
            @Override public void onIsPlayingChanged(boolean playing){if(player!=activePlayer||activeGeneration!=generation)return;pauseButton.setText(player.getPlayWhenReady()?"\u2161":"\u25B6");if(playing)showControls(false);}
            @Override public void onPlayerError(PlaybackException error){if(player!=activePlayer||activeGeneration!=generation)return;ui.removeCallbacks(showBuffer);buffering.setVisibility(View.GONE);showControls(true);dropFailedFeature();toast(playbackFailureMessage(error));}});
        File initialSubtitle=subtitle!=null?subtitle:library.settings().optBoolean("subtitles",true)?cachedSubtitle():null;subtitleCache.protect(initialSubtitle);player.setMediaItem(mediaItem(streams.get(streamIndex),initialSubtitle,library.settings().optString("subtitleLanguage","en")),Math.max(0,position));player.prepare();player.setPlayWhenReady(play);nextHintShown=false;showControls(true);layoutWatchPage();updatePlayerDensity();immersive();ui.removeCallbacks(tick);ui.post(tick);
    }
    private View.OnTouchListener videoTouch;
    static void styleSubtitles(androidx.media3.ui.SubtitleView subtitles,int size){
        if(subtitles==null)return;
        // Older saved choices are scaled Android units. Preserve them exactly.
        subtitles.setFixedTextSize(size==14?android.util.TypedValue.COMPLEX_UNIT_PX:android.util.TypedValue.COMPLEX_UNIT_SP,size);
        subtitles.setApplyEmbeddedStyles(false);
        subtitles.setApplyEmbeddedFontSizes(false);
        subtitles.setStyle(new androidx.media3.ui.CaptionStyleCompat(Color.WHITE,Color.TRANSPARENT,
                Color.TRANSPARENT,androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_NONE,Color.TRANSPARENT,null));
    }
    private void installVideoGestures(){
        video.setResizeMode(androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT);videoZoom=1;videoPanX=0;videoPanY=0;videoContent=video.findViewById(androidx.media3.ui.R.id.exo_content_frame);video.setClipChildren(true);playerRoot.setClipChildren(true);setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);if(Float.isNaN(restoreBrightness))restoreBrightness=getWindow().getAttributes().screenBrightness;
        final android.media.AudioManager audio=(android.media.AudioManager)getSystemService(Context.AUDIO_SERVICE);final float[] down={0,0,0};final float[] startVolume={0};final boolean[] suppressTap={false},systemEdge={false},touchActive={false};final int[] streamOrientation={0};final int[] axis={0};final long[] downPosition={0};
        final ScaleGestureDetector pinch=new ScaleGestureDetector(this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            float initialSpan;
            public boolean onScaleBegin(ScaleGestureDetector detector){
                initialSpan=detector.getCurrentSpan();suppressTap[0]=true;axis[0]=3;
                cancelHold(false);cancelSwipeSeek(false);return true;
            }
            public boolean onScale(ScaleGestureDetector detector){
                if(getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE){
                    float delta=detector.getCurrentSpan()-initialSpan;
                    if(Math.abs(delta)<dp(10))return true;
                    boolean fill=delta>0;
                    int mode=fill?androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM:androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT;
                    if(video.getResizeMode()!=mode||videoZoom!=1){
                        resetVideoZoom();video.setResizeMode(mode);
                        gestureNotice(fill?"Fill screen":"Fit screen","");
                    }
                    initialSpan=detector.getCurrentSpan();
                }else{
                    videoZoom=Math.max(1,Math.min(3,videoZoom*detector.getScaleFactor()));
                    applyVideoTransform();gestureNotice("Zoom",Math.round(videoZoom*100)+"%");
                }
                return true;
            }
        });
        pinch.setQuickScaleEnabled(false);
        pinch.setStylusScaleEnabled(false);
        final GestureDetector taps=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){
            public boolean onDown(android.view.MotionEvent e){down[0]=e.getX();down[1]=e.getY();down[2]=currentBrightness();startVolume[0]=playerVolume==null?0:playerVolume.level();suppressTap[0]=false;axis[0]=0;downPosition[0]=player==null?0:player.getCurrentPosition();return true;}
            public boolean onSingleTapConfirmed(android.view.MotionEvent e){if(suppressTap[0]||player==null)return true;if(visibleControls){ui.removeCallbacks(hideControls);controls.setVisibility(View.GONE);if(playerTopbar!=null)playerTopbar.setVisibility(View.GONE);visibleControls=false;}else showControls(false);return true;}
            public boolean onDoubleTap(android.view.MotionEvent e){if(!suppressTap[0]&&player!=null&&videoZoom<=1)queueSeek(e.getX()<video.getWidth()/2f?-10000:10000);return true;}
            public void onLongPress(android.view.MotionEvent e){if(player==null||suppressTap[0]||videoZoom>1)return;float fraction=down[0]/Math.max(1,video.getWidth());if(fraction<.33f||fraction>.67f){suppressTap[0]=true;beginHold(fraction<.33f?-1:1);}}
            public boolean onScroll(android.view.MotionEvent first,android.view.MotionEvent current,float distanceX,float distanceY){if(player==null||holdPreview)return true;if(axis[0]==3||pinch.isInProgress()){suppressTap[0]=true;return true;}float dx=current.getX()-down[0],dy=current.getY()-down[1];if(axis[0]==0){if(Math.abs(dx)>=dp(10)&&Math.abs(dx)>Math.abs(dy)*1.3f)axis[0]=1;else if(Math.abs(dy)>=dp(10)&&Math.abs(dy)>Math.abs(dx)*1.3f)axis[0]=2;else return true;}suppressTap[0]=true;if(axis[0]==1){if(videoZoom>1){videoPanX-=distanceX;videoPanY-=distanceY;applyVideoTransform();return true;}if(!swipeSeeking){if(player.getDuration()<=0||!player.isCurrentMediaItemSeekable())return true;swipeSeeking=true;swipeWasPlaying=player.getPlayWhenReady();swipeOrigin=downPosition[0];player.pause();ui.removeCallbacks(doSeek);pendingSeek=-1;showControls(false);ui.removeCallbacks(hideControls);}long duration=player.getDuration();if(duration<=0){cancelSwipeSeek(false);return true;}long span=Math.min(120000,Math.max(30000,duration/5));swipeTarget=Policies.seekPosition(swipeOrigin+Math.round(dx/Math.max(1,video.getWidth())*span),player.getDuration());seek.setProgress((int)(swipeTarget*10000/player.getDuration()));clock.setText(time(swipeTarget)+" / "+time(player.getDuration()));long delta=swipeTarget-swipeOrigin;gestureNotice(delta<0?"Back "+time(-delta):"Forward "+time(delta),time(swipeTarget));return true;}float change=-dy/Math.max(dp(120),video.getHeight()*.65f);if(down[0]>=video.getWidth()/2f){setPlayerVolume(startVolume[0]+change*2);}else{float brightness=Math.max(.05f,Math.min(1,down[2]+change));WindowManager.LayoutParams attrs=getWindow().getAttributes();attrs.screenBrightness=brightness;getWindow().setAttributes(attrs);gestureNotice("Brightness",Math.round(brightness*100)+"%");}return true;}
        });
        videoTouch=(view,event)->{int action=event.getActionMasked();if(action==android.view.MotionEvent.ACTION_DOWN){touchActive[0]=true;systemEdge[0]=systemGestureStart(view,event,playerSystemGestureInsets());streamOrientation[0]=getResources().getConfiguration().orientation;}else if(!touchActive[0])return false;
            boolean rotated=streamOrientation[0]!=getResources().getConfiguration().orientation;if(systemEdge[0]||rotated){systemEdge[0]=true;suppressTap[0]=true;android.view.MotionEvent cancelled=android.view.MotionEvent.obtain(event);cancelled.setAction(android.view.MotionEvent.ACTION_CANCEL);pinch.onTouchEvent(cancelled);taps.onTouchEvent(cancelled);cancelled.recycle();cancelHold(false);cancelSwipeSeek(false);if(action==android.view.MotionEvent.ACTION_UP||action==android.view.MotionEvent.ACTION_CANCEL)touchActive[0]=false;return false;}
            if(action==android.view.MotionEvent.ACTION_UP||action==android.view.MotionEvent.ACTION_CANCEL)touchActive[0]=false;if(event.getPointerCount()>1&&axis[0]!=3){
                suppressTap[0]=true;axis[0]=3;cancelHold(false);cancelSwipeSeek(false);
                MotionEvent cancel=MotionEvent.obtain(event);cancel.setAction(MotionEvent.ACTION_CANCEL);taps.onTouchEvent(cancel);cancel.recycle();
            }
            pinch.onTouchEvent(event);
            if(axis[0]==3&&action!=MotionEvent.ACTION_DOWN)return true;
            taps.onTouchEvent(event);if(event.getActionMasked()==android.view.MotionEvent.ACTION_UP){if(holdPreview){suppressTap[0]=true;cancelHold(true);}if(swipeSeeking){suppressTap[0]=true;cancelSwipeSeek(true);}/* Touch taps are committed by onSingleTapConfirmed; accessibility Click is separate. */}else if(event.getActionMasked()==android.view.MotionEvent.ACTION_CANCEL){suppressTap[0]=true;cancelHold(false);cancelSwipeSeek(false);}return true;};video.setOnTouchListener(videoTouch);
    }
    private int[] playerSystemGestureInsets(){
        int[] fallback={dp(24),dp(24),dp(24),dp(24)};WindowInsets insets=root.getRootWindowInsets();if(insets==null)return fallback;
        if(Build.VERSION.SDK_INT>=30){android.graphics.Insets edges=insets.getInsetsIgnoringVisibility(WindowInsets.Type.systemGestures());return minimumGestureInsets(edges.left,edges.top,edges.right,edges.bottom);}
        if(Build.VERSION.SDK_INT>=29){android.graphics.Insets edges=insets.getSystemGestureInsets();return minimumGestureInsets(edges.left,edges.top,edges.right,edges.bottom);}return fallback;
    }
    private int[] minimumGestureInsets(int left,int top,int right,int bottom){int minimum=dp(24);return new int[]{Math.max(minimum,left),Math.max(minimum,top),Math.max(minimum,right),Math.max(minimum,bottom)};}
    private boolean systemGestureStart(View target,android.view.MotionEvent event,int[] reserved){
        int[] at=new int[2];target.getLocationInWindow(at);View decor=getWindow().getDecorView();int width=decor.getWidth(),height=decor.getHeight();if(width<=0)width=getResources().getDisplayMetrics().widthPixels;if(height<=0)height=getResources().getDisplayMetrics().heightPixels;
        float x=at[0]+event.getX(),y=at[1]+event.getY();return x<reserved[0]||y<reserved[1]||x>=width-reserved[2]||y>=height-reserved[3];
    }
    private float currentBrightness(){float value=getWindow().getAttributes().screenBrightness;if(value>=0)return value;try{return android.provider.Settings.System.getInt(getContentResolver(),android.provider.Settings.System.SCREEN_BRIGHTNESS)/255f;}catch(Exception ignored){return .5f;}}
    private void restoreWindowBrightness(){if(!Float.isNaN(restoreBrightness)){WindowManager.LayoutParams attrs=getWindow().getAttributes();attrs.screenBrightness=restoreBrightness;getWindow().setAttributes(attrs);restoreBrightness=Float.NaN;}}
    private void applyVideoTransform(){if(videoContent==null)return;float maxX=videoContent.getWidth()*(videoZoom-1)/2,maxY=videoContent.getHeight()*(videoZoom-1)/2;videoPanX=Math.max(-maxX,Math.min(maxX,videoPanX));videoPanY=Math.max(-maxY,Math.min(maxY,videoPanY));videoContent.setScaleX(videoZoom);videoContent.setScaleY(videoZoom);videoContent.setTranslationX(videoPanX);videoContent.setTranslationY(videoPanY);}
    private void resetVideoZoom(){videoZoom=1;videoPanX=0;videoPanY=0;applyVideoTransform();}
    private void gestureNotice(String title,String value){if(playerRoot==null)return;if(gestureFeedback==null){gestureFeedback=text("",15);gestureFeedback.setGravity(Gravity.CENTER);gestureFeedback.setTypeface(null,Typeface.BOLD);gestureFeedback.setBackground(rounded(0xe91c2226));FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(112),dp(76),Gravity.CENTER);playerRoot.addView(gestureFeedback,lp);}gestureFeedback.animate().cancel();gestureFeedback.setVisibility(View.VISIBLE);gestureFeedback.setAlpha(1);gestureFeedback.setText(title+"\n"+value);gestureFeedback.animate().alpha(0).setStartDelay(800).setDuration(180).start();}
    private void cancelSwipeSeek(boolean commit){if(!swipeSeeking)return;swipeSeeking=false;long target=swipeTarget;pendingSeek=-1;if(player!=null){if(commit&&target>=0)player.seekTo(target);player.setPlayWhenReady(swipeWasPlaying);long position=player.getCurrentPosition(),duration=player.getDuration();if(duration>0){seek.setProgress((int)(position*10000/duration));clock.setText(time(position)+" / "+time(duration));}showControls(false);}}
    private void fadeVolumeHud(){if(volumeHud==null)return;if(volumeHud.hasFocus()||volumeHud.isAccessibilityFocused()){ui.postDelayed(hideVolumeHud,1000);return;}final PlayerLevelSlider shown=volumeHud;shown.animate().alpha(0).setDuration(180).withEndAction(()->shown.setVisibility(View.GONE)).start();}
    private void setPlayerVolume(float value){if(playerVolume==null)return;boolean applied=playerVolume.setLevel(value);if(!applied&&value>1&&!boostUnavailableShown){boostUnavailableShown=true;toast("Volume boost is unavailable on this device.");}showVolumeHud();}
    private void showVolumeHud(){
        if(playerRoot==null||playerVolume==null||playerRoot.getHeight()==0)return;
        if(volumeHud==null){volumeHud=new PlayerLevelSlider(this,this::setPlayerVolume);playerRoot.addView(volumeHud);}
        int top=playerTopbar!=null&&playerTopbar.getVisibility()==View.VISIBLE?playerTopbar.getBottom():0;
        int bottom=controls!=null&&controls.getVisibility()==View.VISIBLE&&controls.getTop()>0?controls.getTop():playerRoot.getHeight();
        int available=bottom-top-dp(32);if(available<dp(96)){controls.setVisibility(View.GONE);if(playerTopbar!=null)playerTopbar.setVisibility(View.GONE);visibleControls=false;top=0;bottom=playerRoot.getHeight();available=bottom-dp(32);}
        int height=Math.min(dp(184),available);FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(52),height,Gravity.TOP|Gravity.RIGHT);lp.topMargin=top+(bottom-top-height)/2;lp.rightMargin=dp(16);WindowInsets inset=root.getRootWindowInsets();if(inset!=null)lp.rightMargin+=Math.max(0,inset.getSystemWindowInsetRight());volumeHud.setLayoutParams(lp);
        boolean hidden=volumeHud.getVisibility()!=View.VISIBLE;volumeHud.animate().cancel();volumeHud.setNormalStep(playerVolume.normalStep());volumeHud.setLevel(playerVolume.level());volumeHud.setVisibility(View.VISIBLE);if(hidden){volumeHud.setAlpha(0);volumeHud.animate().alpha(1).setDuration(120).start();}else volumeHud.setAlpha(1);
        ui.removeCallbacks(hideVolumeHud);ui.postDelayed(hideVolumeHud,1000);
    }
    private void beginHold(int direction){if(player==null||player.getDuration()<=0)return;holdPreview=true;holdDirection=direction;holdStarted=holdLast=SystemClock.elapsedRealtime();holdTarget=player.getCurrentPosition();holdWasPlaying=player.getPlayWhenReady();player.pause();ui.removeCallbacks(doSeek);showControls(false);ui.removeCallbacks(hideControls);ui.post(holdTick);}
    private final Runnable holdTick=new Runnable(){public void run(){if(!holdPreview||player==null)return;long now=SystemClock.elapsedRealtime(),elapsed=now-holdStarted;int speed=elapsed>=6000?16:elapsed>=4000?8:elapsed>=2000?4:2;holdTarget=Policies.seekPosition(holdTarget+holdDirection*(now-holdLast)*speed,player.getDuration());holdLast=now;pendingSeek=holdTarget;if(holdTarget>=0){seek.setProgress((int)(holdTarget*10000/player.getDuration()));clock.setText(time(holdTarget)+" / "+time(player.getDuration()));gestureNotice(holdDirection<0?"Back "+speed+"x":"Forward "+speed+"x",time(holdTarget));}ui.postDelayed(this,100);}};
    private void cancelHold(boolean commit){ui.removeCallbacks(holdTick);if(!holdPreview)return;holdPreview=false;long target=holdTarget;pendingSeek=-1;if(player!=null){if(commit&&target>=0)player.seekTo(target);player.setPlayWhenReady(holdWasPlaying);showControls(false);}}
    private void playbackOptions(){final ExoPlayer expected=player;List<String> labels=new ArrayList<>(Arrays.asList("Volume","Fit screen","Fill screen","Reset zoom"));if(!offline())labels.add("Download video");labels.add("Retry source");choiceSheet("Playback options",labels,-1,which->{if(player==null||player!=expected)return;String action=labels.get(which);if(action.equals("Volume")){showVolumeHud();}else if(action.equals("Fit screen")){video.setResizeMode(androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT);resetVideoZoom();}else if(action.equals("Fill screen")){video.setResizeMode(androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM);resetVideoZoom();}else if(action.equals("Reset zoom"))resetVideoZoom();else if(action.equals("Download video"))requestDownload();else retryPlaybackSource();});}
    private void updatePlayerDensity(){if(player==null||controls==null)return;boolean landscape=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;int safeLeft=0,safeRight=0,safeBottom=0,safeTop=0;WindowInsets insets=root.getRootWindowInsets();if(insets!=null){if(Build.VERSION.SDK_INT>=30){android.graphics.Insets cutout=insets.getInsetsIgnoringVisibility(WindowInsets.Type.displayCutout());android.graphics.Insets nav=insets.getInsets(WindowInsets.Type.navigationBars());safeLeft=Math.max(cutout.left,nav.left);safeRight=Math.max(cutout.right,nav.right);safeTop=cutout.top;safeBottom=Math.max(cutout.bottom,nav.bottom);}else if(Build.VERSION.SDK_INT>=28&&insets.getDisplayCutout()!=null){DisplayCutout cutout=insets.getDisplayCutout();safeLeft=cutout.getSafeInsetLeft();safeRight=cutout.getSafeInsetRight();safeTop=cutout.getSafeInsetTop();safeBottom=cutout.getSafeInsetBottom();}}if(!landscape){safeLeft=0;safeRight=0;safeTop=0;safeBottom=0;}int left=dp(8)+safeLeft,right=dp(8)+safeRight;controls.setPadding(left,landscape?dp(2):0,right,landscape?dp(8)+safeBottom:0);if(playerActionRow!=null){
            int available=playerRoot.getWidth()>0?playerRoot.getWidth():getResources().getDisplayMetrics().widthPixels;boolean inline=landscape&&!largeText()&&available-left-right>=dp(260+48*playerButtons.getChildCount());
            playerActionRow.setOrientation(inline?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
            int transportHeight=Math.max(dp(48),(int)Math.ceil(clock.getTextSize()*(largeText()?2.5f:1.3f)));
            playerTransport.setLayoutParams(new LinearLayout.LayoutParams(inline?dp(260):-1,transportHeight));
            playerSettingsScroll.setVisibility(landscape?View.VISIBLE:View.GONE);playerSettingsScroll.setLayoutParams(new LinearLayout.LayoutParams(inline?0:-1,dp(48),inline?1f:0));
            for(int i=0;i<playerButtons.getChildCount();i++){View child=playerButtons.getChildAt(i);boolean more=i==playerButtons.getChildCount()-1;int width=more?dp(48):largeText()&&child instanceof TextView?Math.max(dp(64),(int)Math.ceil(((TextView)child).getPaint().measureText(((TextView)child).getText().toString()))+dp(24)):0;child.setLayoutParams(new LinearLayout.LayoutParams(width,dp(48),more||largeText()?0:1));}
        }
        layoutPortraitControls(landscape);if(playerTopbar!=null){playerTopbar.getChildAt(1).setVisibility(landscape?View.VISIBLE:View.INVISIBLE);playerTopbar.getChildAt(2).setVisibility(landscape?View.VISIBLE:View.GONE);
            playerTopbar.setBackgroundColor(Color.TRANSPARENT);for(int index:new int[]{0,2}){GradientDrawable backShade=new GradientDrawable();backShade.setShape(GradientDrawable.OVAL);backShade.setColor(0x50000000);playerTopbar.getChildAt(index).setBackground(new android.graphics.drawable.InsetDrawable(backShade,dp(8)));}

            int top=safeTop+dp(2),bottom=dp(2);playerTopbar.setPadding(left,top,right,bottom);FrameLayout.LayoutParams params=(FrameLayout.LayoutParams)playerTopbar.getLayoutParams();params.topMargin=0;params.height=dp(48)+top+bottom;playerTopbar.setLayoutParams(params);}if(seek!=null){ViewGroup.LayoutParams params=seek.getLayoutParams();params.height=dp(48);seek.setLayoutParams(params);}applyVideoTransform();}

    private void layoutPortraitControls(boolean landscape){
        if(portraitChrome==null){
            portraitChrome=row();portraitChrome.setGravity(Gravity.CENTER_VERTICAL);
            portraitPause=new ImageButton(this);portraitPause.setScaleType(ImageView.ScaleType.CENTER);portraitPause.setBackgroundColor(Color.TRANSPARENT);portraitPause.setPadding(dp(12),dp(20),dp(12),dp(4));portraitPause.setContentDescription("Portrait play or pause");accessibleFocus(portraitPause);portraitPause.setOnClickListener(v->togglePlayback());portraitChrome.addView(portraitPause,new LinearLayout.LayoutParams(dp(48),dp(48)));
            portraitClock=text("0:00 / 0:00",10);portraitClock.setGravity(Gravity.CENTER);portraitClock.setSingleLine(true);portraitClock.setEllipsize(TextUtils.TruncateAt.MIDDLE);portraitClock.setIncludeFontPadding(false);portraitClock.setPadding(dp(4),dp(16),dp(4),0);portraitChrome.addView(portraitClock,new LinearLayout.LayoutParams(-2,dp(48)));
            ImageButton full=new ImageButton(this);full.setImageDrawable(new NavIcon("Fullscreen",ink,dp(24)));full.setScaleType(ImageView.ScaleType.CENTER);full.setBackgroundColor(Color.TRANSPARENT);full.setPadding(dp(12),dp(20),dp(12),dp(4));full.setContentDescription("Portrait fullscreen");accessibleFocus(full);full.setOnClickListener(v->setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE));portraitChrome.addView(full,new LinearLayout.LayoutParams(dp(48),dp(48)));
            controls.addView(portraitChrome,new LinearLayout.LayoutParams(-1,dp(48)));
            clock.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence value,int start,int before,int count){updatePortraitClock();}public void afterTextChanged(Editable value){}});
            pauseButton.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence value,int start,int before,int count){updatePortraitPause();}public void afterTextChanged(Editable value){}});
        }
        GradientDrawable shade=new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,new int[]{0xe6101114,0x80101114,0x00101114});
        // Keep 48dp touch targets, while only the bottom 32dp carries visible chrome.
        int padLeft=controls.getPaddingLeft(),padTop=controls.getPaddingTop(),padRight=controls.getPaddingRight(),padBottom=controls.getPaddingBottom();
        controls.setBackground(landscape?shade:new android.graphics.drawable.InsetDrawable(shade,0,dp(16),0,0));
        controls.setPadding(padLeft,padTop,padRight,padBottom);
        ViewGroup parent=(ViewGroup)seek.getParent();
        if(landscape){if(parent!=controls){parent.removeView(seek);controls.addView(seek,0,new LinearLayout.LayoutParams(-1,dp(48)));}seek.setPadding(0,0,0,0);portraitChrome.setVisibility(View.GONE);playerActionRow.setVisibility(View.VISIBLE);}
        else{if(parent!=portraitChrome){parent.removeView(seek);portraitChrome.addView(seek,1,new LinearLayout.LayoutParams(0,dp(48),1));}seek.setPadding(seek.getPaddingLeft(),dp(16),seek.getPaddingRight(),0);portraitChrome.setVisibility(View.VISIBLE);playerActionRow.setVisibility(View.GONE);updatePortraitPause();updatePortraitClock();}
    }
    private void updatePortraitPause(){if(portraitPause==null||pauseButton==null)return;boolean playing=player!=null&&player.getPlayWhenReady();portraitPause.setImageDrawable(new NavIcon(playing?"Pause":"Play",ink,dp(24)));if(Build.VERSION.SDK_INT>=30)portraitPause.setStateDescription(playing?"Playing":"Paused");}
    private void updatePortraitClock(){
        if(portraitClock==null||clock==null)return;CharSequence value=clock.getText();portraitClock.setText(value);portraitClock.setContentDescription(value);
        int available=playerRoot.getWidth()>0?playerRoot.getWidth():getResources().getDisplayMetrics().widthPixels;
        // Reserve both 48dp buttons plus a usable 72dp seek track. Long durations
        // or enlarged system fonts ellipsize visually, with the full time spoken.
        int maxWidth=Math.max(dp(48),available-controls.getPaddingLeft()-controls.getPaddingRight()-dp(96+72));portraitClock.setMaxWidth(maxWidth);
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration config){cancelHold(false);cancelSwipeSeek(false);if(video!=null&&videoZoom!=1)resetVideoZoom();super.onConfigurationChanged(config);if(player==null&&subject!=null)renderWatchPreviewState(watchPreviewState);else layoutWatchPage();immersive();updatePlayerDensity();if(root!=null)root.requestApplyInsets();}
    private void playerSetting(LinearLayout row,String label,Runnable action){Button item=button(label,label,action);item.setTextSize(12);item.setBackgroundColor(Color.TRANSPARENT);item.setTextColor(ink);item.setPadding(dp(4),0,dp(4),0);item.setGravity(Gravity.CENTER);item.setIncludeFontPadding(false);item.setSingleLine(true);item.setEllipsize(TextUtils.TruncateAt.END);row.addView(item,new LinearLayout.LayoutParams(0,dp(48),1));}
    private int controlsTimeout(){android.view.accessibility.AccessibilityManager manager=(android.view.accessibility.AccessibilityManager)getSystemService(ACCESSIBILITY_SERVICE);return Build.VERSION.SDK_INT>=29&&manager!=null?Math.max(4000,manager.getRecommendedTimeoutMillis(4000,android.view.accessibility.AccessibilityManager.FLAG_CONTENT_CONTROLS|android.view.accessibility.AccessibilityManager.FLAG_CONTENT_TEXT|android.view.accessibility.AccessibilityManager.FLAG_CONTENT_ICONS)):4000;}
    private void scheduleControlsHide(){ui.removeCallbacks(hideControls);ui.postDelayed(hideControls,controlsTimeout());}
    private boolean accessibilityFocused(View view){if(view==null)return false;if(view.isAccessibilityFocused())return true;if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++)if(accessibilityFocused(((ViewGroup)view).getChildAt(i)))return true;return false;}
    private boolean protectControls(){for(Dialog sheet:openSheets.keySet())if(sheet.isShowing())return true;android.view.accessibility.AccessibilityManager manager=(android.view.accessibility.AccessibilityManager)getSystemService(ACCESSIBILITY_SERVICE);return dragging||drawerOpen||holdPreview||swipeSeeking||(manager!=null&&manager.isTouchExplorationEnabled())||accessibilityFocused(controls)||accessibilityFocused(playerTopbar)||(keyboardNavigation&&((controls!=null&&controls.hasFocus())||(playerTopbar!=null&&playerTopbar.hasFocus())||(volumeHud!=null&&volumeHud.hasFocus())));}
    private void maybeHideControls(){if(player==null||!player.isPlaying()||!visibleControls)return;if(protectControls()){scheduleControlsHide();return;}controls.setVisibility(View.GONE);if(playerTopbar!=null)playerTopbar.setVisibility(View.GONE);visibleControls=false;}
    @Override public boolean dispatchTouchEvent(MotionEvent event){if(event.getActionMasked()==MotionEvent.ACTION_DOWN){keyboardNavigation=false;if(player!=null&&visibleControls)scheduleControlsHide();}return super.dispatchTouchEvent(event);}
    private final Runnable tick=new Runnable(){@Override public void run(){if(player==null)return;long duration=player.getDuration(),position=swipeSeeking?swipeTarget:holdPreview?holdTarget:player.getCurrentPosition();clock.setText(time(position)+" / "+time(duration));if(!dragging&&pendingSeek<0&&duration>0)seek.setProgress((int)Math.min(10000,position*10000/duration));if(SystemClock.elapsedRealtime()-lastSave>5000){saveProgress(false);lastSave=SystemClock.elapsedRealtime();}if(!swipeSeeking&&!holdPreview&&!nextHintShown&&duration>0&&duration-position<30000&&nextEpisode()!=null){nextHintShown=true;Button next=button("Next episode","Play next episode now",()->{int[] value=nextEpisode();if(value!=null)playSelection(currentAudio,value[0],value[1],true);});addButton(controls,next);showControls(false);}ui.postDelayed(this,500);}};
    private String time(long millis){if(millis<0)return "—";long seconds=millis/1000;return seconds>=3600?String.format(Locale.ROOT,"%d:%02d:%02d",seconds/3600,(seconds/60)%60,seconds%60):String.format(Locale.ROOT,"%d:%02d",seconds/60,seconds%60);}
    private void queueSeek(long delta){if(player==null)return;long duration=player.getDuration();long target=Policies.seekPosition((pendingSeek>=0?pendingSeek:player.getCurrentPosition())+delta,duration);if(target<0)return;pendingSeek=target;seek.setProgress((int)(target*10000/duration));clock.setText(time(target)+" / "+time(duration));ui.removeCallbacks(doSeek);ui.postDelayed(doSeek,250);showControls(false);}
    private void togglePlayback(){if(player==null)return;if(player.getPlaybackState()==Player.STATE_ENDED){player.seekTo(0);player.play();}else if(player.getPlayWhenReady())player.pause();else player.play();showControls(false);}
    private void showControls(boolean focus){if(player==null)return;controls.setVisibility(View.VISIBLE);if(playerTopbar!=null)playerTopbar.setVisibility(View.VISIBLE);visibleControls=true;ui.removeCallbacks(hideControls);scheduleControlsHide();if(focus&&keyboardNavigation)pauseButton.requestFocus();}
    private void saveProgress(boolean complete){if(player==null||subject==null)return;try{library.progress(subject,season,episode,player.getCurrentPosition(),player.getDuration(),complete);}catch(Exception ignored){}}
    private void releasePlayer(){cancelQualityRefresh();for(Dialog sheet:new ArrayList<>(openSheets.keySet())){sheet.setOnDismissListener(null);sheet.dismiss();}openSheets.clear();keyboardNavigation=false;recoveryRequest++;recoveringSource=false;lastRecoveryAt=0;playbackNeedsDetail=false;captionRequest++;cancelHold(false);cancelSwipeSeek(false);ui.removeCallbacks(hideVolumeHud);if(volumeHud!=null)volumeHud.animate().cancel();volumeHud=null;if(playerVolume!=null){playerVolume.close();playerVolume=null;}restoreWindowBrightness();if(gestureFeedback!=null)gestureFeedback.animate().cancel();videoContent=null;playerTopbar=null;gestureFeedback=null;if(episodeDialog!=null){episodeDialog.setOnDismissListener(null);episodeDialog.dismiss();episodeDialog=null;}episodeDrawer=null;ui.removeCallbacks(tick);ui.removeCallbacks(hideControls);ui.removeCallbacks(showBuffer);ui.removeCallbacks(doSeek);pendingSeek=-1;if(player!=null){saveProgress(player.getPlaybackState()==Player.STATE_ENDED);if(video!=null)video.setPlayer(null);if(mediaSession!=null){mediaSession.release();mediaSession=null;}player.release();player=null;}if(subtitleCache!=null)subtitleCache.protect(null);drawerOpen=false;visibleControls=false;}
    private void leavePlayer(){boolean local=offline();setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);releasePlayer();immersive();generation++;subject=null;browse(local?"Downloads":route);}
    private int[] nextEpisode(){if(subject==null||subject.optInt("subjectType")!=2)return null;for(Map.Entry<Integer,int[]> entry:seasons.entrySet())for(int number:entry.getValue())if(entry.getKey()>season||(entry.getKey()==season&&number>episode))return new int[]{entry.getKey(),number};return null;}
    interface SheetChoice {void choose(int index);}
    private View accessibilityFocus(View view){if(view==null)return null;if(view.isAccessibilityFocused())return view;if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++){View found=accessibilityFocus(((ViewGroup)view).getChildAt(i));if(found!=null)return found;}return null;}
    private void finishSheet(Dialog dialog){Runnable closed=openSheets.remove(dialog);if(closed!=null)closed.run();}
    private Dialog choiceSheet(String title,List<String> labels,int selected,SheetChoice action){LinearLayout rows=column();final Dialog[] holder={null};for(int i=0;i<labels.size();i++){final int choice=i;LinearLayout row=sheetRow(labels.get(i),i==selected);row.setOnClickListener(v->{holder[0].dismiss();action.choose(choice);});rows.addView(row,new LinearLayout.LayoutParams(-1,-2));}holder[0]=showSheet(title,rows);return holder[0];}
    private LinearLayout sheetRow(String label,boolean selected){LinearLayout row=row();row.setPadding(dp(12),dp(8),dp(12),dp(8));row.setMinimumHeight(dp(50));row.setBackground(rounded(selected?selectionColor:Color.TRANSPARENT));TextView name=text(label,15);name.setTextColor(selected?accent:ink);name.setMaxLines(Integer.MAX_VALUE);name.setEllipsize(null);row.addView(name,new LinearLayout.LayoutParams(0,-2,1));TextView mark=text(selected?"\u2713":"",18);mark.setTextColor(accent);row.addView(mark,new LinearLayout.LayoutParams(dp(24),-2));row.setClickable(true);accessibleFocus(row);row.setContentDescription(label+(selected?", selected":""));return row;}
    private Dialog showSheet(String title,LinearLayout rows){return showSheet(title,rows,null);}
    private Dialog showSheet(String title,LinearLayout rows,View footer){
        View accessibleOrigin=accessibilityFocus(root);final View origin=accessibleOrigin!=null?accessibleOrigin:getWindow().getDecorView().findFocus();final boolean restoreAccessible=accessibleOrigin!=null;Dialog dialog=new Dialog(this);LinearLayout sheet=column();GradientDrawable shape=new GradientDrawable();shape.setColor(surface);shape.setCornerRadii(new float[]{dp(20),dp(20),dp(20),dp(20),0,0,0,0});sheet.setBackground(shape);int bottom=dp(16);WindowInsets inset=root.getRootWindowInsets();if(Build.VERSION.SDK_INT>=30&&inset!=null)bottom+=inset.getInsets(WindowInsets.Type.navigationBars()).bottom;sheet.setPadding(dp(16),dp(10),dp(16),bottom);
        View handle=new View(this);handle.setBackground(rounded(0xff596064));LinearLayout.LayoutParams handleLp=new LinearLayout.LayoutParams(dp(32),dp(4));handleLp.gravity=Gravity.CENTER_HORIZONTAL;handleLp.bottomMargin=dp(8);sheet.addView(handle,handleLp);LinearLayout header=row();TextView heading=text(title,18);heading.setTypeface(null,Typeface.BOLD);heading.setMaxLines(largeText()?2:1);heading.setEllipsize(TextUtils.TruncateAt.END);heading.setGravity(Gravity.CENTER_VERTICAL);heading.setIncludeFontPadding(false);header.addView(heading,new LinearLayout.LayoutParams(0,Math.max(dp(48),Math.round(18*getResources().getDisplayMetrics().scaledDensity*(largeText()?2.5f:1.3f))+dp(8)),1));Button close=button("\u00D7","Close "+title,dialog::dismiss);close.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,24);close.setBackgroundColor(Color.TRANSPARENT);header.addView(close,new LinearLayout.LayoutParams(dp(48),dp(48)));sheet.addView(header);
        ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);scroll.addView(rows);int available=root.getHeight()>0?root.getHeight():getResources().getDisplayMetrics().heightPixels;int chrome=dp(20)+Math.max(dp(48),Math.round(18*getResources().getDisplayMetrics().scaledDensity*(largeText()?2.5f:1.3f))+dp(8))+bottom+(footer==null?0:dp(60));int maximum=Math.max(dp(48),Math.min(dp(420),(int)(available*.88f)-chrome));rows.measure(View.MeasureSpec.makeMeasureSpec(Math.min(root.getWidth(),dp(440))-dp(32),View.MeasureSpec.AT_MOST),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));sheet.addView(scroll,new LinearLayout.LayoutParams(-1,Math.min(maximum,rows.getMeasuredHeight())));if(footer!=null)sheet.addView(footer,new LinearLayout.LayoutParams(-1,-2));dialog.setContentView(sheet);Window window=dialog.getWindow();if(window!=null){window.setBackgroundDrawableResource(android.R.color.transparent);window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);WindowManager.LayoutParams attrs=window.getAttributes();attrs.dimAmount=.45f;attrs.gravity=Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL;attrs.width=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE?Math.min(dp(440),getResources().getDisplayMetrics().widthPixels):WindowManager.LayoutParams.MATCH_PARENT;attrs.height=WindowManager.LayoutParams.WRAP_CONTENT;window.setAttributes(attrs);window.setNavigationBarColor(surface);if(Build.VERSION.SDK_INT>=30)window.setDecorFitsSystemWindows(false);}dialog.setCanceledOnTouchOutside(true);dialog.show();openSheets.put(dialog,()->{if(player!=null)showControls(false);ui.post(()->{if(origin!=null&&origin.isAttachedToWindow()&&openSheets.isEmpty()){if(restoreAccessible)origin.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS,null);else if(keyboardNavigation)origin.requestFocus();}});});dialog.setOnDismissListener(d->finishSheet(dialog));sheet.setTranslationY(dp(30));sheet.setAlpha(0);sheet.animate().translationY(0).alpha(1).setDuration(180).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();return dialog;
    }
    private void qualityDialog(){final List<JSONObject> choices=new ArrayList<>(streams);final ExoPlayer expected=player;List<String> names=new ArrayList<>();for(JSONObject source:choices)names.add(QualityRecovery.label(source.optInt("resolution")));choiceSheet("Video quality",names,streamIndex,which->{if(player==null||player!=expected||which<0||which>=choices.size())return;JSONObject selected=choices.get(which);int found=-1;for(int n=0;n<streams.size();n++){JSONObject candidate=streams.get(n);String id=selected.optString("resourceId"),link=selected.optString("resourceLink");if(selected.optInt("resolution")==candidate.optInt("resolution")&&(!id.isEmpty()?id.equals(candidate.optString("resourceId")):!link.isEmpty()&&link.equals(candidate.optString("resourceLink")))){found=n;break;}}if(found<0){toast("That quality changed. Please open quality again.");return;}long position=player.getCurrentPosition();boolean playing=player.getPlayWhenReady();streamIndex=found;generation++;startStream(position,playing,null);loadCaptions();});}
    private void audioDialog(){if(subject==null)return;final ExoPlayer expected=player;final int expectedGeneration=generation;final String expectedTitle=subject.optString("subjectId");List<Tracks.Group> groups=player==null?Collections.emptyList():player.getCurrentTracks().getGroups();List<String> names=new ArrayList<>();List<Format> formats=new ArrayList<>();List<Runnable> actions=new ArrayList<>();int selected=-1;for(Tracks.Group group:groups)if(group.getType()==C.TRACK_TYPE_AUDIO)for(int i=0;i<group.length;i++){if(!group.isTrackSupported(i))continue;final int index=i;Format format=group.getTrackFormat(i);if(group.isTrackSelected(i))selected=formats.size();formats.add(format);actions.add(()->{if(player!=null){player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setOverrideForType(new TrackSelectionOverride(group.getMediaTrackGroup(),index)).build());if(format.language!=null)try{library.settings().put("audioLanguage",format.language);library.save();}catch(Exception error){problem(error);}}});}
        names.addAll(AudioLabels.tracks(formats,Locale.getDefault()));Set<String> editionIds=new HashSet<>();editionIds.add(currentAudio!=null?currentAudio.optString("subjectId"):subject.optString("subjectId"));JSONArray dubs=subject.optJSONArray("dubs");if(dubs!=null)for(int i=0;i<dubs.length();i++){JSONObject dub=dubs.optJSONObject(i);if(dub==null||dub.optInt("type",-1)!=0||dub.optString("subjectId").isEmpty()||!editionIds.add(dub.optString("subjectId")))continue;names.add(AudioLabels.editionName(dub.optString("lanName"),dub.optString("lanCode"),i+1,Locale.getDefault()));actions.add(()->{try{JSONObject selection=new JSONObject(subject.toString()).put("subjectId",dub.getString("subjectId"));playSelection(selection,season,episode,true);}catch(Exception e){problem(e);}});}
        if(names.isEmpty()){LinearLayout rows=column();TextView note=text(player==null?"No additional audio options were returned for this title.":"No extra audio tracks for this video.",14);note.setTextColor(secondary);note.setPadding(dp(12),dp(12),dp(12),dp(18));rows.addView(note);showSheet("Audio",rows);return;}choiceSheet("Audio",names,selected,which->{if(player==expected&&generation==expectedGeneration&&subject!=null&&expectedTitle.equals(subject.optString("subjectId")))actions.get(which).run();});}

    private void loadCaptions(){loadCaptions(true);}
    private void loadCaptions(boolean automatic){if(streams.isEmpty()||currentAudio==null)return;JSONObject source=streams.get(streamIndex),audio=currentAudio;final ExoPlayer expected=player;final int request=captionRequest,listing=++captionListRequest;work(()->api.captions(audio,source),result->{if(player!=expected||listing!=captionListRequest)return;captions=result;if(automatic&&request==captionRequest&&library.settings().optBoolean("subtitles",true)){String preferred=library.settings().optString("subtitleLanguage","en");for(JSONObject caption:captions)if(caption.optString("lan",caption.optString("lanCode",caption.optString("language"))).equalsIgnoreCase(preferred)){useCaption(caption);break;}}});}
    private void subtitleDialog(){final ExoPlayer expected=player;final List<JSONObject> choices=new ArrayList<>(captions);List<String> labels=new ArrayList<>();labels.add("Off");int selected=library.settings().optBoolean("subtitles",true)?-1:0;String preferred=library.settings().optString("subtitleLanguage","en");for(JSONObject caption:choices){String language=caption.optString("lan",caption.optString("lanCode",caption.optString("language")));if(language.equalsIgnoreCase(preferred)&&selected!=0)selected=labels.size();labels.add(caption.optString("lanName",caption.optString("language",caption.optString("lan","Subtitle"))));}labels.add("Reload available subtitles");int reload=labels.size()-1;choiceSheet("Subtitles",labels,selected,which->{if(player!=expected)return;if(which==reload){loadCaptions();return;}if(which==0){captionRequest++;try{library.settings().put("subtitles",false);library.save();if(player!=null)player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT,true).build());}catch(Exception error){problem(error);}}else useCaption(choices.get(which-1));});}

    private File cachedSubtitle(){
        if(currentAudio==null||streams.isEmpty())return null;
        String language=library.settings().optString("subtitleLanguage","en");
        String identity=currentAudio.optString("subjectId")+":"+season+":"+episode+":"+streams.get(streamIndex).optString("resourceId")+":"+language;
        return subtitleCache.find(identity);
    }
    private void useCaption(JSONObject caption){final int request=++captionRequest;final ExoPlayer expected=player;if(expected==null||currentAudio==null||streams.isEmpty())return;String language=caption.optString("lan",caption.optString("lanCode",caption.optString("language","en")));String url=caption.optString("url",caption.optString("captionUrl",caption.optString("subtitleUrl")));if(!url.startsWith("https://"))return;String identity=currentAudio.optString("subjectId")+":"+season+":"+episode+":"+streams.get(streamIndex).optString("resourceId")+":"+language;
        work(()->{File cached=subtitleCache.find(identity);if(cached!=null)return cached;String path=Uri.parse(url).getPath();String extension=path!=null&&path.toLowerCase(Locale.ROOT).endsWith(".vtt")?".vtt":".srt";return subtitleCache.put(identity,extension,api.captionBytes(url,SubtitleCache.MAX_FILE_BYTES));},file->{if(player==null||player!=expected||request!=captionRequest)return;if(!file.isFile()){toast("Subtitle cache changed. Choose the subtitle again.");return;}library.settings().put("subtitles",true).put("subtitleLanguage",language);library.save();subtitleCache.protect(file);MediaItem item=player.getCurrentMediaItem();if(item!=null&&item.localConfiguration!=null)for(MediaItem.SubtitleConfiguration existing:item.localConfiguration.subtitleConfigurations)if(existing.uri.equals(Uri.fromFile(file))){player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT,false).build());return;}long position=player.getCurrentPosition();boolean playing=player.getPlayWhenReady();player.setMediaItem(mediaItem(streams.get(streamIndex),file,language),position);player.prepare();player.setPlayWhenReady(playing);player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT,false).build());},error->{if(player==expected&&request==captionRequest)toast("Subtitles could not load or be saved. Check connection and storage, or choose another subtitle.");});}

    private String playbackFailureMessage(PlaybackException error){
        switch(error.errorCode){
            case PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED:case PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT:return "Connection interrupted. Check your connection and retry, or go back.";
            case PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS:return "The video address is unavailable. Retry to refresh it, choose another quality, or go back.";
            case PlaybackException.ERROR_CODE_DECODING_FAILED:case PlaybackException.ERROR_CODE_DECODER_INIT_FAILED:case PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED:return "This video format could not play. Choose another quality or go back.";
            default:return "Playback stopped. Retry, choose another quality, or go back.";
        }
    }
    private void retryPlaybackSource(){
        if(player==null||recoveringSource)return;
        long now=SystemClock.elapsedRealtime();if(lastRecoveryAt>0&&now-lastRecoveryAt<2000)return;
        final ExoPlayer expected=player;
        if(offline()){boolean requested=expected.getPlayWhenReady();expected.prepare();expected.setPlayWhenReady(requested);return;}
        if(currentAudio==null||streams.isEmpty()||streamIndex<0||streamIndex>=streams.size())return;
        final JSONObject audio=currentAudio;final int se=season,ep=episode,quality=streams.get(streamIndex).optInt("resolution",1080),request=++recoveryRequest;
        cancelQualityRefresh();recoveringSource=true;lastRecoveryAt=now;showControls(true);toast("Refreshing video source\u2026");
        work(()->api.freshPlayback(audio,se,ep,quality),sources->{
            if(player!=expected||request!=recoveryRequest)return;recoveringSource=false;
            if(sources.isEmpty()){toast("No playable source is available. Choose another quality or go back.");showControls(true);return;}
            int chosen=0;for(int i=0;i<sources.size();i++)if(sources.get(i).optInt("resolution")==quality){chosen=i;break;}
            JSONObject source=sources.get(chosen);MediaItem previous=expected.getCurrentMediaItem();if(previous==null)return;
            // Retain the current player, audio overrides, caption file/off state, volume and zoom.
            // Read position/intent now so a Pause or seek made during lookup is respected too.
            long position=Math.max(0,expected.getCurrentPosition());boolean play=expected.getPlayWhenReady();
            captionListRequest++;captions=new ArrayList<>();streams=new ArrayList<>(sources);streamIndex=chosen;
            expected.setMediaItem(previous.buildUpon().setUri(source.optString("resourceLink")).build(),position);expected.prepare();expected.setPlayWhenReady(play);loadCaptions(false);
            if(source.optInt("resolution")!=quality)toast("Previous quality is unavailable. Using "+source.optInt("resolution")+"p.");
        },error->{if(player!=expected||request!=recoveryRequest)return;recoveringSource=false;showControls(true);toast("Could not refresh the video. Check your connection, retry, or go back.");});
    }
    private void showEpisodeDrawer(){if(player==null||seasons.isEmpty()||drawerOpen)return;showControls(false);showEpisodeSheet(season);}
    /** Episodes uses the same native sheet and rows as the other phone player menus. */
    private void showEpisodeSheet(int displayedSeason){
        if(player==null||!seasons.containsKey(displayedSeason))return;
        if(episodeDialog!=null){openSheets.remove(episodeDialog);episodeDialog.setOnDismissListener(null);episodeDialog.dismiss();}
        drawerOpen=true;ui.removeCallbacks(hideControls);
        LinearLayout rows=column();
        HorizontalScrollView seasonScroll=new HorizontalScrollView(this);seasonScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout seasonChoices=row();seasonChoices.setPadding(0,0,0,dp(8));
        for(int number:seasons.keySet()){
            Button choice=button("Season "+number,"Show season "+number+(number==displayedSeason?", selected":""),()->{if(number!=displayedSeason)showEpisodeSheet(number);});
            choice.setTextSize(14);choice.setSingleLine(true);choice.setTextColor(number==displayedSeason?accent:secondary);choice.setBackground(rounded(number==displayedSeason?selectionColor:Color.TRANSPARENT));
            LinearLayout.LayoutParams chip=new LinearLayout.LayoutParams(-2,dp(48));chip.rightMargin=dp(4);seasonChoices.addView(choice,chip);if(number==displayedSeason)choice.post(()->seasonScroll.smoothScrollTo(Math.max(0,choice.getLeft()-dp(12)),0));
        }
        seasonScroll.addView(seasonChoices);rows.addView(seasonScroll,new LinearLayout.LayoutParams(-1,-2));
        View currentRow=null;int[] numbers=seasons.get(displayedSeason);
        if(numbers!=null)for(int number:numbers){
            final boolean current=displayedSeason==season&&number==episode;
            LinearLayout item=sheetRow("Episode "+number+(current?player.getPlayWhenReady()?"  \u00b7  Playing":"  \u00b7  Paused":""),current);
            item.setContentDescription("Play season "+displayedSeason+" episode "+number+(current?", current":""));
            item.setOnClickListener(v->{hideEpisodeDrawer();if(!current&&player!=null)playSelection(currentAudio,displayedSeason,number,true);});
            rows.addView(item,new LinearLayout.LayoutParams(-1,-2));if(current)currentRow=item;
        }
        Dialog dialog=showSheet("Seasons & episodes",rows);episodeDialog=dialog;
        episodeDrawer=(ViewGroup)rows.getParent().getParent();episodeDrawer.setContentDescription("Seasons and episodes panel");
        dialog.setOnDismissListener(d->{finishSheet(dialog);if(episodeDialog==dialog){drawerOpen=false;episodeDialog=null;episodeDrawer=null;if(player!=null)showControls(false);}});
        final View selected=currentRow;if(selected!=null)selected.post(()->{if(episodeDialog==dialog){android.graphics.Rect area=new android.graphics.Rect();selected.getDrawingRect(area);selected.requestRectangleOnScreen(area,true);}});
    }
    private void hideEpisodeDrawer(){drawerOpen=false;if(episodeDialog!=null){Dialog dialog=episodeDialog;episodeDialog=null;dialog.dismiss();}episodeDrawer=null;if(player!=null)showControls(false);}

    private void settings(){
        ScrollView scroll=new ScrollView(this);LinearLayout list=column();list.setPadding(dp(16),dp(12),dp(16),dp(24));TextView label=text("YOUR LIBRARY",11);label.setLetterSpacing(.12f);label.setTextColor(secondary);list.addView(label);
        list.addView(settingRow("My list","Titles you want to watch",()->browse("My list")));list.addView(settingRow("Continue watching","Pick up where you left off",()->browse("History")));list.addView(settingRow("Downloads","Videos saved on this phone",()->browse("Downloads")));
        list.addView(settingRow("Back up library","Save My list and watch history to a file",()->libraryTransfer.export(false)));list.addView(settingRow("Restore library backup","Merge saved titles and watch progress",libraryTransfer::restore));
        list.addView(settingRow("App icon",AppLogos.name(this),()->AppLogos.show(this,bg,panel,ink,accent,secondary,()->browse("Settings"))));
        TextView preferences=text("PLAYBACK",11);preferences.setLetterSpacing(.12f);preferences.setTextColor(secondary);preferences.setPadding(0,dp(26),0,dp(8));list.addView(preferences);list.addView(settingRow("Subtitle size",library.settings().optInt("subtitleSize",14)==14?"14 px":library.settings().optInt("subtitleSize",14)+" sp",()->choiceSheet("Subtitle size",Arrays.asList("14 px","18 sp","22 sp","24 sp","28 sp","32 sp"),Arrays.asList(14,18,22,24,28,32).indexOf(library.settings().optInt("subtitleSize",14)),which->{try{library.settings().put("subtitleSize",new int[]{14,18,22,24,28,32}[which]);library.save();browse("Settings");}catch(Exception e){problem(e);}})));

        CheckBox subtitleDefault=new CheckBox(this);subtitleDefault.setText("Load subtitles automatically");subtitleDefault.setTextColor(ink);subtitleDefault.setMinHeight(dp(48));subtitleDefault.setChecked(library.settings().optBoolean("subtitles",true));subtitleDefault.setOnCheckedChangeListener((view,checked)->{try{library.settings().put("subtitles",checked);library.save();}catch(Exception e){problem(e);}});list.addView(subtitleDefault);
        list.addView(settingRow("Subtitle language",library.settings().optString("subtitleLanguage","en"),()->languagePreference("Subtitle language","subtitleLanguage","en")));
        list.addView(settingRow("Preferred embedded audio",library.settings().optString("audioLanguage","").isEmpty()?"Original / default":library.settings().optString("audioLanguage"),()->languagePreference("Preferred audio language","audioLanguage","")));
        list.addView(settingRow("Clear cached subtitles","Keeps My list, history and the subtitle currently playing",()->workOn(images,()->subtitleCache.clear(),count->toast(count+" cached subtitle files removed."),error->toast("Some cached subtitles could not be removed. Try again."))));
        CheckBox recent=new CheckBox(this);recent.setText("Save recent searches");recent.setTextColor(ink);recent.setMinHeight(dp(48));recent.setChecked(library.settings().optBoolean("saveRecentSearches",true));recent.setOnCheckedChangeListener((view,checked)->{try{library.settings().put("saveRecentSearches",checked);library.save();}catch(Exception error){problem(error);}});list.addView(recent);list.addView(settingRow("Clear recent searches","Keeps My list and watch progress",()->{clearRecentSearches();toast("Recent searches cleared.");}));
        CheckBox updates=new CheckBox(this);updates.setText("Optional update reminders");updates.setTextColor(ink);updates.setChecked(UpdateNotice.enabled(this));updates.setMinHeight(dp(48));updates.setOnCheckedChangeListener((view,checked)->UpdateNotice.enabled(this,checked));list.addView(updates);
        list.addView(updateCheckRow(null,null,null));
        list.addView(settingRow("Notifications","App updates, followed shows and daily highlights",()->PushPreferences.show(this,bg,panel,ink,accent,secondary)));
        list.addView(settingRow("About MovieBox","Version, privacy and open-source licenses",()->AboutLegal.show(this,bg,panel,ink,accent,secondary)));
        list.addView(settingRow("Help and support","Installation, playback and troubleshooting",()->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://emransm877.github.io/moviebox-projects/android-app/")))));
        TextView about=text("MovieBox  "+BuildConfig.VERSION_NAME+" \u00B7 build "+BuildConfig.VERSION_CODE,12);about.setTextColor(secondary);about.setPadding(0,dp(28),0,dp(8));list.addView(about);TextView note=text("Independent local build. Titles, languages and qualities depend on the source service.",12);note.setTextColor(secondary);note.setLineSpacing(dp(2),1);list.addView(note);scroll.addView(list);content.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
    }

    private void languagePreference(String title,String key,String fallback){
        List<String> codes=Arrays.asList("","en","hi","bn","ta","te","fr","es","ar");List<String> names=Arrays.asList("Original / default","English","Hindi","Bangla","Tamil","Telugu","French","Spanish","Arabic");
        choiceSheet(title,names,codes.indexOf(library.settings().optString(key,fallback)),which->{try{library.settings().put(key,codes.get(which));library.save();browse("Settings");}catch(Exception error){problem(error);}});
    }
    private View updateCheckRow(SharedPreferences preferences,UpdateNotice.Checker checker,java.util.concurrent.Executor executor){
        LinearLayout item=(LinearLayout)settingRow("Check for updates","MovieBox "+BuildConfig.VERSION_NAME,()->{});item.setTag("moviebox-manual-update-row");item.setMinimumHeight(dp(64));
        item.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf((accent&0x00ffffff)|0x38000000),rounded(surface),rounded(Color.WHITE)));item.setPadding(dp(14),dp(8),dp(12),dp(8));
        LinearLayout copy=(LinearLayout)item.getChildAt(0);TextView title=(TextView)copy.getChildAt(0);View arrow=item.getChildAt(1);ProgressBar progress=new ProgressBar(this);progress.setVisibility(View.GONE);progress.setContentDescription("Checking for updates");item.addView(progress,new LinearLayout.LayoutParams(dp(24),dp(24)));final boolean[] checking={false};
        UpdateNotice.Feedback feedback=busy->{checking[0]=busy;item.setEnabled(!busy);title.setText(busy?"Checking for updates":"Check for updates");item.setContentDescription(busy?"Checking for updates":"Check for updates, MovieBox "+BuildConfig.VERSION_NAME);arrow.setVisibility(busy?View.GONE:View.VISIBLE);progress.setVisibility(busy?View.VISIBLE:View.GONE);};
        item.setOnClickListener(v->{if(checking[0])return;if(checker==null)UpdateNotice.check(this,root,()->player!=null,true,feedback);else UpdateNotice.check(this,root,()->player!=null,true,preferences,checker,System::currentTimeMillis,executor,feedback);});return item;
    }
    private View settingRow(String title,String subtitle,Runnable action){LinearLayout row=row();row.setPadding(dp(14),dp(8),dp(12),dp(8));row.setBackground(rounded(surface));LinearLayout copy=column();TextView name=text(title,15);name.setTypeface(null,Typeface.BOLD);copy.addView(name);TextView detail=text(subtitle,12);detail.setTextColor(secondary);copy.addView(detail);row.addView(copy,new LinearLayout.LayoutParams(0,-2,1));TextView arrow=text("\u203A",26);arrow.setTextColor(secondary);row.addView(arrow);row.setContentDescription(title+", "+subtitle);row.setClickable(true);accessibleFocus(row);row.setOnClickListener(v->action.run());LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(8);row.setLayoutParams(lp);return row;}

    private void removeSelected(){if(selected.isEmpty()){toast("Select one or more titles first.");return;}new AlertDialog.Builder(this).setTitle("Remove "+selected.size()+" selected titles?").setMessage("This removes saved entries on this device.").setPositiveButton("Remove",(dialog,which)->{try{library.removeTitles(route.equals("History")?"history":"list",selected);selected.clear();browse(route);}catch(Exception e){problem(e);}}).setNegativeButton("Cancel",null).show();}
    private void problem(Exception error){if(status!=null)status.setText(error.getMessage()==null?"That request could not finish. Try again.":error.getMessage());toast(error.getMessage()==null?"Request failed. Try again.":error.getMessage());}
    private void toast(String message){Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
    @Override public boolean dispatchKeyEvent(KeyEvent event){if(event.getAction()==KeyEvent.ACTION_DOWN)lastRemoteInput=SystemClock.elapsedRealtime();if(player!=null&&event.getAction()==KeyEvent.ACTION_DOWN){int key=event.getKeyCode();if(key==KeyEvent.KEYCODE_TAB||key==KeyEvent.KEYCODE_DPAD_UP||key==KeyEvent.KEYCODE_DPAD_DOWN||key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT||key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_ENTER)keyboardNavigation=true;if((key==KeyEvent.KEYCODE_VOLUME_UP||key==KeyEvent.KEYCODE_VOLUME_DOWN)&&playerVolume!=null){playerVolume.adjust(key==KeyEvent.KEYCODE_VOLUME_UP?1:-1);showVolumeHud();return true;}if(volumeHud!=null&&volumeHud.hasFocus()&&(key==KeyEvent.KEYCODE_DPAD_UP||key==KeyEvent.KEYCODE_DPAD_DOWN))return volumeHud.onKeyDown(key,event);if(key==KeyEvent.KEYCODE_BACK){if(drawerOpen)hideEpisodeDrawer();else if(landscapePlayer())setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);else if(visibleControls){controls.setVisibility(View.GONE);if(playerTopbar!=null)playerTopbar.setVisibility(View.GONE);visibleControls=false;}else leavePlayer();return true;}if(key==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE){togglePlayback();return true;}if(key==KeyEvent.KEYCODE_MEDIA_PLAY){player.play();return true;}if(key==KeyEvent.KEYCODE_MEDIA_PAUSE){player.pause();showControls(true);return true;}if(!drawerOpen&&!visibleControls){if(key==KeyEvent.KEYCODE_DPAD_UP&&subject.optInt("subjectType")==2){if(event.getRepeatCount()==0)showEpisodeDrawer();return true;}if(key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT){queueSeek(key==KeyEvent.KEYCODE_DPAD_LEFT?-10000:10000);return true;}if(key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_ENTER){if(event.getRepeatCount()==0)togglePlayback();showControls(true);return true;}if(key==KeyEvent.KEYCODE_DPAD_DOWN||key==KeyEvent.KEYCODE_DPAD_UP){showControls(true);return true;}}else if(!drawerOpen){ui.removeCallbacks(hideControls);scheduleControlsHide();}}
        return super.dispatchKeyEvent(event);}
    @Override public void onBackPressed(){if(player!=null){if(landscapePlayer()){setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);return;}leavePlayer();return;}if(subject!=null){subject=null;browse(route);return;}if(route.equals("Search")){browse(searchOrigin);return;}if(!route.equals("Discover")){browse("Discover");return;}super.onBackPressed();}
    @Override protected void onPause(){super.onPause();if(player!=null){saveProgress(false);player.pause();}if(library!=null)library.save();}
    @Override protected void onStop(){super.onStop();stopped=true;generation++;releasePlayer();}
    @Override protected void onResume(){super.onResume();immersive();if(stopped&&root!=null&&library!=null){setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);if(offline()){subject=null;browse("Downloads");}else if(subject!=null){openDetail(subject,false);}else browse(route);}stopped=false;if(root!=null&&library!=null)UpdateNotice.presentPending(this,root,()->player!=null);}
    @Override protected void onDestroy(){PhoneDownloads.close(this);if(libraryTransfer!=null)libraryTransfer.close();generation++;releasePlayer();ui.removeCallbacksAndMessages(null);network.shutdownNow();detailWork.shutdownNow();if(artworkLoader!=null)artworkLoader.close();images.shutdownNow();if(library!=null)library.close();if(api!=null)api.close();super.onDestroy();}
}
