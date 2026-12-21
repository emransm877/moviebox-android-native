package org.emransm.moviebox.phone;
import org.junit.Test;import java.util.*;import static org.junit.Assert.*;
public class PushRegistryPolicyTest{
 @Test public void defaultOrRevokedConsentSendsNoShowIds(){Set<String> shows=new HashSet<>(Arrays.asList("123","456"));assertTrue(PushRegistryPolicy.subjects(false,true,true,shows).isEmpty());assertTrue(PushRegistryPolicy.subjects(true,false,true,shows).isEmpty());assertTrue(PushRegistryPolicy.subjects(true,true,false,shows).isEmpty());}
 @Test public void onlyCanonicalPublicIdsAndBoundedListLeaveDevice(){Set<String> shows=new HashSet<>(Arrays.asList("123","0004","-1","offline:file:///secret","1e3",""));assertEquals(Collections.singleton("123"),PushRegistryPolicy.subjects(true,true,true,shows));for(int n=1;n<=300;n++)shows.add(Integer.toString(n));assertEquals(200,PushRegistryPolicy.subjects(true,true,true,shows).size());}
 @Test public void installationAndCapabilityValidationIsStrict(){assertTrue(PushRegistryPolicy.id("c45fc36d-2d17-4518-aea1-c85b03579b6e"));assertFalse(PushRegistryPolicy.id("account@example.com"));assertFalse(PushRegistryPolicy.id("../../../data"));assertTrue(PushRegistryPolicy.capability("abcdefghijklmnopqrstuvwxyz123456"));assertFalse(PushRegistryPolicy.capability("short"));assertFalse(PushRegistryPolicy.capability("https://bad.example/capability"));}
}
