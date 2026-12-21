package org.emransm.moviebox.phone;

/** External destinations are fixed, HTTPS and owner-controlled. No arbitrary redirect input. */
final class LegalLinks {
    static final String SOURCE="https://github.com/emransm877/moviebox-android-native";
    static final String SUPPORT="https://emransm877.github.io/moviebox-projects/android-app/";
    static final String ISSUES="https://github.com/emransm877/moviebox-android-native/issues";
    private LegalLinks() {}
    static boolean allowed(String url){return SOURCE.equals(url)||SUPPORT.equals(url)||ISSUES.equals(url);}
}
