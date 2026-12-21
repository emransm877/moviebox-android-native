package org.emransm.moviebox.phone;

import org.json.*;
import java.util.*;
import java.text.SimpleDateFormat;

/** Only the Discover hero. Never change the catalogue, history or the active player. */
final class HomeSpotlight {
    static final int LIMIT=8, BUDGET=12;
    static final String[] FIELDS={"originalLanguage","originalLanguageName","languageName","language","countryCode",
            "imdbRatingCount","imdbVotes","voteCount","isTrending","isPopular","popularityRank","latestSeasonDate",
            "hasResource","vipLocked","requireMemberType","isTrailer","isComingSoon","isAvailable","isBollywood",
            "isCam","isCAM","isPreview","isLowQuality","isUnavailable","locked","isVip","requiredVipLevel",
            "quality","qualityTag","qualityLabel","versionName","releaseStatus","status","originalLanguageCode",
            "imdbVoteCount","seasonReleaseDate","isForbid","limited","industry","_spotlightExcluded"};
    private static String lower(String s){return s.trim().toLowerCase(Locale.ROOT);}
    private static String key(JSONObject o){return lower(o.optString("title")).replaceAll("\\s*[\\[(][^\\])]*[\\])]\\s*$","").trim();}
    private static boolean recent(String value,SimpleDateFormat date,long now){
        if(!value.matches("\\d{4}-\\d{2}-\\d{2}"))return false;
        try{long age=now-date.parse(value).getTime();return age>=0&&age<366L*86400000;}catch(Exception ignored){return false;}
    }
    private static final java.util.regex.Pattern POOR=java.util.regex.Pattern.compile(
            "(?i)(^|[^a-z0-9])((hd|hq)?[ ._-]?(cam(rip|print|era print)?|ts|tc)|telesync|telecine|pre[ ._-]?dvd(rip)?|screener|trailer|teaser|preview|low[ ._-]?quality|coming soon|unavailable)(?![a-z0-9])");
    private static boolean flag(JSONObject o,String key){
        return o.optBoolean(key)||o.optInt(key)!=0;
    }
    static boolean available(JSONObject o){
        if(o==null||TitleAvailability.comingSoon(o))return false;
        for(String key:new String[]{"vipLocked","requireMemberType","isTrailer","isComingSoon","isCam","isCAM",
                "isPreview","isLowQuality","isUnavailable","locked","isVip","requiredVipLevel","isForbid","limited","_spotlightExcluded"})
            if(flag(o,key))return false;
        for(String key:new String[]{"hasResource","isAvailable"})if(o.has(key)&&!flag(o,key))return false;
        for(String key:new String[]{"title","quality","qualityTag","qualityLabel","versionName","resourceName",
                "fileName","releaseStatus","status","coverLabel","resourceDetectors"})
            if(POOR.matcher(o.optString(key)).find())return false;
        return !o.has("accessStrategy")||available(o.optJSONObject("accessStrategy"));
    }
    static boolean offer(JSONObject source){
        if(!available(source))return false;
        long size=source.optLong("size"),duration=source.optLong("duration");
        if(size<0||duration<0||size>0&&size<3145728L||duration>0&&duration<300)return false;
        try{
            java.net.URI uri=new java.net.URI(source.optString("resourceLink"));
            return "https".equalsIgnoreCase(uri.getScheme())&&uri.getHost()!=null&&uri.getUserInfo()==null
                    &&uri.getPath().length()>1&&!POOR.matcher(uri.getPath().replaceFirst("(?i)\\.ts$","")).find();
        }catch(Exception ignored){return false;}
    }
    private static String text(JSONObject o,String... keys){
        for(String field:keys)if(!o.isNull(field)&&!o.optString(field).trim().isEmpty())return lower(o.optString(field));
        return "";
    }
    // Four eligible market/type buckets. Missing facts may be checked once via normal detail.
    private static final int INCOMPLETE=4, REJECT=-1;
    private static int bucket(JSONObject o,long now){
        int type=o.optInt("subjectType");
        String id=text(o,"subjectId"),title=text(o,"title");
        if((type!=1&&type!=2)||id.isEmpty()||id.equals("0")||!available(o)||!(o.opt("title") instanceof String)
                ||title.matches("unknown|untitled|n/a|null|"))return REJECT;
        String release=type==2?text(o,"latestSeasonDate","seasonReleaseDate","releaseDate"):text(o,"releaseDate");
        if(!release.isEmpty()){
            SimpleDateFormat date=new SimpleDateFormat("yyyy-MM-dd",Locale.US);date.setLenient(false);
            date.setTimeZone(TimeZone.getTimeZone("Asia/Dhaka"));
            if(!recent(release,date,now))return REJECT;
        }
        String country=text(o,"countryName","countryCode");
        String lang=text(o,"originalLanguage","originalLanguageCode","originalLanguageName","languageName","language");
        boolean us=country.matches("united states( of america)?|usa|us|u\\.s\\.a\\.");
        boolean india=country.matches("india|in|ind");
        boolean bollywood=flag(o,"isBollywood")||text(o,"industry").equals("bollywood");
        if(!country.isEmpty()&&!us&&!india||us&&!lang.isEmpty()&&!lang.matches("(en|eng|english)([-_].*)?")
                ||india&&!lang.isEmpty()&&!lang.matches("(hi|hin|hindi)([-_].*)?"))return REJECT;
        int rank=o.optInt("popularityRank");
        boolean popular=flag(o,"isPopular")||flag(o,"isTrending")||rank>0&&rank<=100;
        long votes=-1;
        for(String field:new String[]{"imdbRatingCount","imdbVotes","voteCount","imdbVoteCount"}){
            String value=text(o,field).replace(",","");
            if(value.isEmpty())continue;
            try{votes=Math.max(votes,Long.parseLong(value));}catch(NumberFormatException ignored){return REJECT;}
        }
        if(!popular&&votes>=0&&votes<1000)return REJECT;
        double rating=o.optDouble("imdbRatingValue",0);
        if(!popular&&votes<0&&o.has("imdbRatingValue")&&(rating<6||rating>10))return REJECT;
        if(country.isEmpty()||release.isEmpty()||india&&lang.isEmpty()&&!bollywood||
                !popular&&votes<0&&!(rating>=6&&rating<=10))return INCOMPLETE;
        return (india?2:0)+type-1;
    }
    static List<JSONObject> picks(List<JSONObject> feed,Set<String> failed,long now,Random random){
        List<List<JSONObject>> bins=new ArrayList<>();
        for(int i=0;i<4;i++)bins.add(new ArrayList<>());
        List<JSONObject> sparse=new ArrayList<>();
        Set<String> ids=new HashSet<>(),names=new HashSet<>();
        for(JSONObject o:feed){
            if(o==null||failed.contains(o.optString("subjectId")))continue;
            int bin=bucket(o,now);
            if(bin==REJECT||!ids.add(o.optString("subjectId"))||!names.add(key(o)))continue;
            if(bin==INCOMPLETE)sparse.add(o);else bins.get(bin).add(o);
        }
        for(List<JSONObject> bin:bins)Collections.shuffle(bin,random);
        Collections.shuffle(bins,random);
        Collections.shuffle(sparse,random);
        List<JSONObject> result=new ArrayList<>();
        for(int n=0;n<BUDGET;n++)for(List<JSONObject> bin:bins)
            if(n<bin.size()&&result.size()<BUDGET)result.add(bin.get(n));
        for(JSONObject item:sparse){if(result.size()>=BUDGET)break;result.add(item);}
        return result;
    }
    static int[] target(JSONObject detail,JSONObject history){
        if(detail.optInt("subjectType")==1)return new int[]{0,0};
        TreeMap<Integer,int[]> seasons=new TreeMap<>();
        JSONArray rows=detail.optJSONArray("seasons");
        for(int i=0;rows!=null&&i<rows.length();i++){
            JSONObject row=rows.optJSONObject(i);if(row==null||row.optInt("se")<=0)continue;
            int[] episodes=Policies.episodes(row.optString("allEp"),row.optInt("maxEp"));
            if(episodes.length>0)seasons.put(row.optInt("se"),episodes);
        }
        if(seasons.isEmpty())return null;
        int[] result={seasons.firstKey(),seasons.firstEntry().getValue()[0]};
        long latest=-1;
        for(Iterator<String> it=history.keys();it.hasNext();){
            JSONObject row=history.optJSONObject(it.next());if(row==null||row.optBoolean("completed")||row.optLong("position")<1000||row.optLong("updated")<=latest)continue;
            JSONObject title=row.optJSONObject("subject");int s=row.optInt("season"),e=row.optInt("episode");
            if(title==null||!title.optString("subjectId").equals(detail.optString("subjectId"))||!seasons.containsKey(s))continue;
            for(int number:seasons.get(s))if(number==e){result=new int[]{s,e};latest=row.optLong("updated");break;}
        }
        return result;
    }
    static JSONObject verified(Api service,JSONObject item,JSONObject history,int preferred)throws Exception{
        long now=System.currentTimeMillis();
        int group=bucket(item,now);
        if(group==REJECT||Thread.currentThread().isInterrupted())return null;
        JSONObject detail=item.optInt("subjectType")==2||group==INCOMPLETE?service.detail(item):item;
        if(!available(detail)||!item.optString("subjectId").equals(detail.optString("subjectId"))
                ||item.optInt("subjectType")!=detail.optInt("subjectType"))return null;
        JSONObject display=item;
        if(detail!=item){
            display=new JSONObject(item.toString());
            for(String key:FIELDS)if(!detail.isNull(key)&&!detail.optString(key).trim().isEmpty())display.put(key,detail.opt(key));
            for(String key:new String[]{"releaseDate","countryName","imdbRatingValue"})
                if(!detail.isNull(key)&&!detail.optString(key).trim().isEmpty())display.put(key,detail.opt(key));
            int verified=bucket(display,now);if(verified==REJECT||verified==INCOMPLETE)return null;
        }else if(group==INCOMPLETE)return null;
        int[] target=target(detail,history);if(target==null||Thread.currentThread().isInterrupted())return null;
        List<JSONObject> streams=service.initialPlayback(detail,target[0],target[1],preferred);
        // Watch starts at index zero. A valid alternative cannot repair a bad first choice.
        return streams!=null&&!streams.isEmpty()&&offer(streams.get(0))?display:null;
    }
    private HomeSpotlight(){}
}
