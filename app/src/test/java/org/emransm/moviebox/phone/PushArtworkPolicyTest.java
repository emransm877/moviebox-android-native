package org.emransm.moviebox.phone;
import org.junit.Test;
import java.io.*;
import static org.junit.Assert.*;
public class PushArtworkPolicyTest {
 @Test public void onlyExactPublicArtworkHostsAndPaths(){assertTrue(PushArtworkPolicy.safe("https://pbcdn.aoneroom.com/image/2026/a.jpg"));assertTrue(PushArtworkPolicy.safe("https://pbcdnw.aoneroom.com/image/b.webp"));for(String bad:new String[]{"http://pbcdn.aoneroom.com/image/a.jpg","https://pbcdn.aoneroom.com.evil.test/image/a.jpg","https://user@pbcdn.aoneroom.com/image/a.jpg","https://pbcdn.aoneroom.com:443/image/a.jpg","https://pbcdn.aoneroom.com/image/a.jpg?token=secret","https://pbcdn.aoneroom.com/image/a.jpg#x","https://pbcdn.aoneroom.com/video/a.mp4","https://pbcdn.aoneroom.com/image/%2e%2e/x","https://127.0.0.1/image/a.png","https://pbcdn.aoneroom.com/image/../x",null,""})assertFalse(String.valueOf(bad),PushArtworkPolicy.safe(bad));}
 @Test public void mimeMustBeSupportedRaster(){assertTrue(PushArtworkPolicy.imageMime("image/jpeg; charset=binary"));assertFalse(PushArtworkPolicy.imageMime("text/html"));assertFalse(PushArtworkPolicy.imageMime("image/svg+xml"));assertFalse(PushArtworkPolicy.imageMime(null));}
 @Test public void boundsUnknownSizeAndDeadline()throws Exception{assertArrayEquals(new byte[]{1,2},PushArtworkPolicy.bounded(new ByteArrayInputStream(new byte[]{1,2}),System.currentTimeMillis()+1000));try{PushArtworkPolicy.bounded(new ByteArrayInputStream(new byte[PushArtworkPolicy.MAX_BYTES+1]),System.currentTimeMillis()+10000);fail("oversize");}catch(IOException expected){}try{PushArtworkPolicy.bounded(new ByteArrayInputStream(new byte[]{1}),0);fail("deadline");}catch(IOException expected){}}
}
