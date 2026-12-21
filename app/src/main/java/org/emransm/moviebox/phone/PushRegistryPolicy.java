package org.emransm.moviebox.phone;
import java.util.*;
final class PushRegistryPolicy {
 static Set<String> subjects(boolean enabled,boolean permission,boolean followed,Set<String> values){Set<String> result=new TreeSet<>();if(!enabled||!permission||!followed||values==null)return result;for(String value:values)if(value!=null&&value.matches("[1-9][0-9]{0,19}")){if(result.size()>=200)break;result.add(value);}return result;}
 static boolean id(String value){return value!=null&&value.matches("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");}
 static boolean capability(String value){return value!=null&&value.matches("[A-Za-z0-9_-]{24,512}");}
}
