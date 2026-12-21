package org.emransm.moviebox.phone;
import org.junit.Test;
import static org.junit.Assert.*;
import java.nio.file.*;
import java.nio.charset.*;
public class LegalAssetsTest {
 private Path root(){Path base=Paths.get(System.getProperty("user.dir"));return Files.isDirectory(base.resolve("app/src/main/assets"))?base:base.getParent();}
 private String read(Path path)throws Exception{return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(Files.readAllBytes(path))).toString();}
 @Test public void offlineNoticesMatchSourceDocuments()throws Exception{Path base=root(), assets=base.resolve("app/src/main/assets/licenses");assertEquals(read(base.resolve("LICENSE")),read(assets.resolve("PROJECT-MIT.txt")));assertEquals(read(base.resolve("docs/PRIVACY.md")),read(assets.resolve("PRIVACY.txt")));assertEquals(read(base.resolve("THIRD_PARTY_NOTICES.md")),read(assets.resolve("THIRD-PARTY-NOTICES.txt")));}
 @Test public void fullApacheTextAndRuntimeInventoryAreBundled()throws Exception{Path assets=root().resolve("app/src/main/assets/licenses");String apache=read(assets.resolve("APACHE-2.0.txt"));assertTrue(apache.contains("Version 2.0, January 2004"));assertTrue(apache.contains("END OF TERMS AND CONDITIONS"));assertFalse(apache.contains("junit:junit"));String inventory=read(assets.resolve("DEPENDENCIES.txt"));assertTrue(inventory.contains("androidx.media3:media3-exoplayer:1.8.1"));assertTrue(inventory.contains("androidx.recyclerview:recyclerview:1.3.2"));assertTrue(inventory.contains("com.google.guava:guava:33.3.1-android"));assertTrue(inventory.contains("org.jetbrains.kotlin:kotlin-stdlib:"));assertFalse(inventory.contains("junit:junit"));assertTrue(inventory.contains("com.google.firebase:firebase-messaging:25.1.3"));assertTrue(inventory.contains("BSD-3-Clause"));assertTrue(read(assets.resolve("GOOGLE-ANDROID-SDK-LICENSE.txt")).contains("14. General Legal Terms"));assertTrue(read(assets.resolve("PROTOBUF-BSD-3-CLAUSE.txt")).contains("Redistribution and use"));}
}
