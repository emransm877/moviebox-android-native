package org.emransm.moviebox.phone;

import java.net.URI;
import java.net.URLDecoder;
import java.util.*;

/** Strict, non-executing incoming-title contract. Links never accept source URLs or credentials. */
final class TitleLink {
    final String subjectId; final int season, episode;
    private TitleLink(String id,int se,int ep){subjectId=id;season=se;episode=ep;}
    static TitleLink parse(String raw){
        if(raw==null||raw.length()>2048)return null;
        try{
            URI uri=new URI(raw);
            if(uri.getUserInfo()!=null||uri.getPort()!=-1||uri.getRawFragment()!=null)return null;
            boolean custom="moviebox".equals(uri.getScheme())&&"watch".equals(uri.getHost())&&(uri.getPath().isEmpty()||"/".equals(uri.getPath()));
            boolean web="https".equals(uri.getScheme())&&"emransm877.github.io".equals(uri.getHost())&&"/moviebox-projects/watch/".equals(uri.getPath());
            if(!custom&&!web||uri.getRawQuery()==null)return null;
            Map<String,String> query=new HashMap<>();
            for(String part:uri.getRawQuery().split("&",-1)){
                String[] pair=part.split("=",-1);if(pair.length!=2)return null;
                String key=URLDecoder.decode(pair[0],"UTF-8"),value=URLDecoder.decode(pair[1],"UTF-8");
                if(!Arrays.asList("subjectId","season","episode").contains(key)||query.put(key,value)!=null)return null;
            }
            String id=query.get("subjectId");if(id==null||!id.matches("[0-9]{1,32}"))return null;
            int se=number(query.get("season")),ep=number(query.get("episode"));
            if(se<0||ep<0||ep>0&&se==0)return null;
            return new TitleLink(id,se,ep);
        }catch(Exception invalid){return null;}
    }
    private static int number(String raw){if(raw==null)return 0;if(!raw.matches("[1-9][0-9]{0,3}"))return -1;return Integer.parseInt(raw);}
    int[] selection(Map<Integer,int[]> seasons,boolean series){
        if(!series)return season==0&&episode==0?new int[]{0,0}:null;
        if(seasons.isEmpty())return null;
        int se=season==0?Collections.min(seasons.keySet()):season;
        int[] episodes=seasons.get(se);if(episodes==null||episodes.length==0)return null;
        int ep=episode==0?episodes[0]:episode;
        for(int value:episodes)if(value==ep)return new int[]{se,ep};
        return null;
    }
    static String shareUrl(String id,int season,int episode){try{return url(id,season,episode);}catch(IllegalArgumentException unshareable){return "https://emransm877.github.io/moviebox-projects/";}}
    static String url(String id,int season,int episode){
        String value="https://emransm877.github.io/moviebox-projects/watch/?subjectId="+id+(season>0?"&season="+season:"")+(episode>0?"&episode="+episode:"");
        if(parse(value)==null)throw new IllegalArgumentException("Invalid title selection");return value;
    }
}
