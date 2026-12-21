package org.emransm.moviebox.phone;
import org.junit.Test;
import static org.junit.Assert.*;
public class LegalLinksTest {
    @Test public void onlyOwnerControlledDestinationsAreOpened(){assertTrue(LegalLinks.allowed(LegalLinks.SOURCE));assertTrue(LegalLinks.allowed(LegalLinks.SUPPORT));assertTrue(LegalLinks.allowed(LegalLinks.ISSUES));}
    @Test public void rejectsUntrustedRedirectsAndSchemes(){for(String value:new String[]{null,"","javascript:alert(1)","http://github.com/emransm877/moviebox-android-native","https://github.com.evil.example/emransm877/moviebox-android-native","https://github.com@evil.example/emransm877/moviebox-android-native",LegalLinks.SOURCE+"?redirect=https://evil.example",LegalLinks.SOURCE+"#fragment","intent://watch"})assertFalse(String.valueOf(value),LegalLinks.allowed(value));}
}
