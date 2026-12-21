package org.emransm.moviebox.phone;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

/** Refresh the menu only. Never force a quality, change an entitlement, or seek. */
final class QualityRecovery {
    static final long CACHE_MS = 45_000L;
    static long delayMs(int attempt, int best, boolean canRefresh) {
        if (!canRefresh || best <= 0 || best > 480) return 0;
        if (attempt == 0) return CACHE_MS + 1_000;
        if (attempt == 1) return 2 * CACHE_MS + 2_000;
        return 0;
    }
    static boolean transientFailure(Exception failure) {
        if (failure instanceof Api.ServiceHttpException) {
            int status = ((Api.ServiceHttpException)failure).status;
            return status == 408 || status == 500 || status == 502 || status == 503 || status == 504;
        }
        return failure instanceof SocketTimeoutException || failure instanceof ConnectException
            || failure instanceof UnknownHostException;
    }
    static String label(int resolution) {
        return resolution == 2160 ? "2160p (4K)" : resolution + "p";
    }
    private QualityRecovery() {}
}
