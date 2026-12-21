package org.emransm.moviebox.phone;

import org.junit.Test;
import static org.junit.Assert.*;

public class QualityRecoveryTest {
    @Test public void labelShowsActualResolution() {
        assertEquals("2160p (4K)",QualityRecovery.label(2160));
        assertEquals("1080p",QualityRecovery.label(1080));
    }
    @Test public void boundedRechecksOutliveTheSourceCache() {
        assertTrue(QualityRecovery.delayMs(0,480,true)>QualityRecovery.CACHE_MS);
        assertTrue(QualityRecovery.delayMs(1,480,true)>QualityRecovery.delayMs(0,480,true));
        assertEquals(0,QualityRecovery.delayMs(2,480,true));
        assertEquals(0,QualityRecovery.delayMs(100,360,true));
    }
    @Test public void noConsentOrAlreadyHdMeansNoRetry() {
        assertEquals(0,QualityRecovery.delayMs(0,480,false));
        for(int q:new int[]{0,720,1080,2160})assertEquals(0,QualityRecovery.delayMs(0,q,true));
    }
    @Test public void neverLoopOnAccessLimitsOrUnknownErrors() {
        for(int code:new int[]{400,401,402,403,404,441,429,451})
            assertFalse(QualityRecovery.transientFailure(new Api.ServiceHttpException(code)));
        assertFalse(QualityRecovery.transientFailure(new java.io.IOException()));
        assertFalse(QualityRecovery.transientFailure(new Api.NoSourcesException()));
        assertFalse(QualityRecovery.transientFailure(new InterruptedException()));
    }
    @Test public void recoverOnlyFromTemporaryNetworkFailures() {
        assertTrue(QualityRecovery.transientFailure(new java.net.SocketTimeoutException()));
        assertTrue(QualityRecovery.transientFailure(new java.net.ConnectException()));
        for(int code:new int[]{408,500,502,503,504})
            assertTrue(QualityRecovery.transientFailure(new Api.ServiceHttpException(code)));
    }
    @Test public void bothFormatsRespectEntitlementsAtAllFourQualities() {
        for(int q:new int[]{480,720,1080,2160})for(int type:new int[]{1,2}){
            assertTrue(Policies.eligibleResource(type,1,2,1,2,0,false,q,800000000,2400));
            assertFalse(Policies.eligibleResource(type,1,2,1,2,1,false,q,800000000,2400));
            assertFalse(Policies.eligibleResource(type,1,2,1,2,0,true,q,800000000,2400));
        }
    }
}
