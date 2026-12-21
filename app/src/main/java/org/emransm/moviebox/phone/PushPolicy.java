package org.emransm.moviebox.phone;

import java.util.Map;
import java.text.SimpleDateFormat;
import java.util.Locale;

/** Notification data can select a public title or an update check, never a media/APK URL. */
final class PushPolicy {
    static final String BASE="https://emransm877.github.io/moviebox-projects/";
    final String type,eventId,title,body,link,subjectId,imageUrl;
    private PushPolicy(String type,String event,String title,String body,String link,String id,String image){this.type=type;eventId=event;this.title=title;this.body=body;this.link=link;subjectId=id;imageUrl=image;}
    static PushPolicy parse(Map<String,String> data){
        if(data==null)return null;String image=PushArtworkPolicy.safe(data.get("image_url"))?data.get("image_url"):"";String type=data.get("type"),event=data.get("event_id"),title=data.get("title"),body=data.get("body"),link=data.get("link");
        if(!text(title,120)||!text(body,500)||event==null||event.length()>100)return null;
        if("episode".equals(type)){
            TitleLink selection=TitleLink.parse(link);String id=data.get("subjectId"),se=data.get("season"),ep=data.get("episode");
            if(selection==null||id==null||!id.matches("[1-9][0-9]{0,19}")||!id.equals(selection.subjectId)||selection.season<=0||selection.episode<=0||!Integer.toString(selection.season).equals(se)||!Integer.toString(selection.episode).equals(ep)||!("episode:"+id+":"+se+":"+ep).equals(event))return null;
            return new PushPolicy(type,event,title,body,TitleLink.url(id,selection.season,selection.episode),id,image);
        }
        if("release".equals(type)){
            String version=data.get("version"),digest=data.get("sha256");
            if(version==null||!version.matches("(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)")||!("release:"+version).equals(event)||digest==null||!digest.matches("[a-f0-9]{64}")||!(BASE+"android-app/").equals(link))return null;
            return new PushPolicy(type,event,title,body,link,"","");
        }
        if("daily".equals(type)&&BASE.equals(link)&&dailyEvent(event))return new PushPolicy(type,event,title,body,link,"",image);
        return null;
    }
    static boolean dailyEvent(String event){if(event==null||!event.matches("daily:[0-9]{4}-[0-9]{2}-[0-9]{2}"))return false;try{SimpleDateFormat format=new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT);format.setLenient(false);return event.substring(6).equals(format.format(format.parse(event.substring(6))));}catch(Exception invalid){return false;}}
    private static boolean text(String value,int max){if(value==null||value.trim().isEmpty()||value.length()>max)return false;for(int n=0;n<value.length();n++)if(value.charAt(n)<32)return false;return true;}
}
