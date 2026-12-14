package net.smartlogic.unitconverter.helper;

import android.content.Context;
import android.os.SystemClock;
import android.telephony.TelephonyManager;
import java.util.Locale;
import java.util.Set;

/** Shared gating for app-open and Measure ads: weak markets, background time and show caps. */
final class AdPolicy {
    static final long MIN_BACKGROUND_MS = 30_000L;
    static final long APP_OPEN_MIN_GAP_MS = 4 * 60_000L;
    /** Markets with little or no demand in the AdMob report: one request per session at most. */
    private static final Set<String> WEAK = Set.of("BD", "PK", "RU", "IR", "TH", "UG", "RO", "CD", "KH", "YE");
    private static boolean weakMarketUsed;

    private AdPolicy() { }

    static boolean isWeakMarket(Context context) {
        String country = null;
        try {
            TelephonyManager tm = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
            if (tm != null) country = tm.getSimCountryIso();
        } catch (RuntimeException ignored) { }
        if (country == null || country.isEmpty()) country = Locale.getDefault().getCountry();
        return country != null && WEAK.contains(country.toUpperCase(Locale.ROOT));
    }

    /** Weak markets get one ad request per process; other markets are unrestricted. */
    static synchronized boolean allowRequest(Context context) {
        if (!isWeakMarket(context)) return true;
        if (weakMarketUsed) return false;
        weakMarketUsed = true;
        return true;
    }

    static long now() { return SystemClock.elapsedRealtime(); }
}
