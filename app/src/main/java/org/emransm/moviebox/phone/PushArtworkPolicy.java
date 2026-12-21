package org.emransm.moviebox.phone;
import java.net.URI;
import java.io.*;
/** Public catalogue art only. Never accepts media links, credentials or arbitrary hosts. */
final class PushArtworkPolicy {
 static final int MAX_BYTES=2*1024*1024;
 static boolean safe(String url){if(url==null||url.length()>2048)return false;try{URI u=new URI(url);String host=u.getHost();return "https".equals(u.getScheme())&&("pbcdn.aoneroom.com".equals(host)||"pbcdnw.aoneroom.com".equals(host))&&u.getRawUserInfo()==null&&u.getPort()==-1&&u.getRawQuery()==null&&u.getRawFragment()==null&&u.getRawPath()!=null&&u.getRawPath().startsWith("/image/")&&!u.getRawPath().contains("%")&&!u.getRawPath().contains("..")&&u.getRawPath().length()>7;}catch(Exception invalid){return false;}}
 static boolean imageMime(String mime){if(mime==null)return false;String type=mime.split(";",2)[0].trim().toLowerCase(java.util.Locale.ROOT);return type.equals("image/jpeg")||type.equals("image/png")||type.equals("image/webp")||type.equals("image/gif");}
 static byte[] bounded(InputStream input,long deadline)throws IOException{ByteArrayOutputStream output=new ByteArrayOutputStream();byte[] block=new byte[8192];int count;while((count=input.read(block))!=-1){if(System.currentTimeMillis()>deadline||output.size()+count>MAX_BYTES)throw new IOException("Artwork limit reached");output.write(block,0,count);}return output.toByteArray();}
}
