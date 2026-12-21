package org.emransm.moviebox.phone;
import androidx.test.platform.app.InstrumentationRegistry;import org.junit.Test;import java.io.*;import java.security.*;import static org.junit.Assert.*;
public final class UpgradeStateDigestProbe {
 @Test public void captureLibraryDigest()throws Exception{android.content.Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();File f=new File(c.getFilesDir(),"library.json");assertTrue(f.isFile());MessageDigest digest=MessageDigest.getInstance("SHA-256");try(InputStream in=new FileInputStream(f)){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)digest.update(b,0,n);}StringBuilder hex=new StringBuilder();for(byte value:digest.digest())hex.append(String.format(java.util.Locale.ROOT,"%02x",value));assertFalse(c.getSharedPreferences("moviebox-optional-updates",0).getBoolean("enabled",true));try(FileWriter out=new FileWriter(new File(c.getExternalFilesDir(null),"upgrade-digest.txt"))){out.write(hex.toString());}}
}
