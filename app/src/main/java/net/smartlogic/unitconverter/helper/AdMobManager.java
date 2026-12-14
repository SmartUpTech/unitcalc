package net.smartlogic.unitconverter.helper;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import com.google.android.libraries.ads.mobile.sdk.MobileAds;
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest;
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError;
import com.google.android.libraries.ads.mobile.sdk.common.PreloadConfiguration;
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig;
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd;
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback;
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd;
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback;
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdPreloader;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.UserMessagingPlatform;
import net.smartlogic.unitconverter.BuildConfig;
import net.smartlogic.unitconverter.R;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback;
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError;

/** Consent-gated rewarded inventory. No banner or unsolicited interstitial requests. */
public final class AdMobManager {
    private static AdMobManager instance;
    private static boolean gamesAdShowing;
    private static boolean themeAdShowing;
    private static final String GAMES_PRELOAD_ID = "games_rewarded";
    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Runnable> readyCallbacks = new ArrayList<>();
    private boolean initialized;
    private boolean consentRefreshFinished;
    private boolean gamesConsentUpdating;
    private boolean gamesConsentChecked;
    private boolean gamesPreloadStarted;

    private boolean initializationStarted;

    private AdMobManager(Context context) {
        this.context = context.getApplicationContext();
    }

    private void initializeSdkIfEligible() {
        if (initializationStarted || !canRequestAds() || gamesConsentUpdating) return;
        initializationStarted = true;
        // Next-Gen initialization can block: run once, after consent, off the UI thread.
        new Thread(() -> {
            try {
                MobileAds.initialize(context,
                        new InitializationConfig.Builder(context.getString(R.string.am_app_id)).build(),
                        status -> main.post(() -> {
                            initialized = true;
                            List<Runnable> callbacks = new ArrayList<>(readyCallbacks);
                            readyCallbacks.clear();
                            for (Runnable callback : callbacks) callback.run();
                        }));
            } catch (RuntimeException error) {
                android.util.Log.w("AdMobManager", "Unable to initialize ads", error);
                main.post(() -> {
                    initializationStarted = false;
                    gamesPreloadStarted = false;
                    readyCallbacks.clear();
                });
            }
        }, "mobile-ads-init").start();
    }

    public boolean isInitialized() { return initialized; }

    public static synchronized AdMobManager getInstance(Context context) {
        if (instance == null) instance = new AdMobManager(context);
        return instance;
    }

    public void onSdkReady(Runnable callback) {
        if (initialized) callback.run();
        else {
            readyCallbacks.add(callback);
            initializeSdkIfEligible();
        }
    }

    static boolean isValidAdUnitId(String id) {
        return id != null && id.matches("ca-app-pub-[0-9]{16}/[0-9]{10}");
    }

    private String gamesAdUnit() {
        return BuildConfig.DEBUG ? "ca-app-pub-3940256099942544/5224354917"
                : context.getString(R.string.am_rewarded_ad_unit);
    }

    /** Refresh consent before any ad requests, including app-open. */
    public void prepareGamesAds(Activity activity, BooleanSupplier stillVisible, Runnable onPrivacyUpdated) {
        if (gamesConsentUpdating) return;
        if (gamesConsentChecked) {
            startGamesPreloading();
            AppOpenManager.onConsentChanged();
            return;
        }
        gamesConsentUpdating = true;
        ConsentInformation consent = UserMessagingPlatform.getConsentInformation(context);
        consent.requestConsentInfoUpdate(activity, new ConsentRequestParameters.Builder().build(), () -> {
            onPrivacyUpdated.run();
            if (!activity.isFinishing() && !activity.isDestroyed() && stillVisible.getAsBoolean()) {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity, error -> {
                    gamesConsentUpdating = false;
                    gamesConsentChecked = consent.canRequestAds();
                    consentRefreshFinished = true;
                    onPrivacyUpdated.run();
                    startGamesPreloading();
                    AppOpenManager.onConsentChanged();
                });
            } else {
                gamesConsentUpdating = false;
                gamesConsentChecked = consent.canRequestAds();
                consentRefreshFinished = true;
                startGamesPreloading();
                AppOpenManager.onConsentChanged();
            }
        }, error -> {
            gamesConsentUpdating = false;
            gamesConsentChecked = consent.canRequestAds();
            consentRefreshFinished = true;
            onPrivacyUpdated.run();
            startGamesPreloading();
            AppOpenManager.onConsentChanged();
        });
    }

    private void startGamesPreloading() {
        if (gamesPreloadStarted || gamesConsentUpdating || !canRequestAds() || !isValidAdUnitId(gamesAdUnit())) return;
        gamesPreloadStarted = true;
        onSdkReady(() -> {
            if (!canRequestAds() || gamesConsentUpdating) { gamesPreloadStarted = false; return; }
            RewardedAdPreloader.start(GAMES_PRELOAD_ID,
                    new PreloadConfiguration(new AdRequest.Builder(gamesAdUnit()).build()));
        });
    }

    public boolean isConsentUpdating() { return gamesConsentUpdating; }

    public boolean canRequestAds() {
        return consentRefreshFinished && UserMessagingPlatform.getConsentInformation(context).canRequestAds();
    }

    public boolean isGamesPrivacyOptionsRequired() {
        return UserMessagingPlatform.getConsentInformation(context).getPrivacyOptionsRequirementStatus()
                == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED;
    }

    public void showGamesPrivacyOptions(Activity activity) {
        if (!isGamesPrivacyOptionsRequired()) return;
        AppOpenManager.invalidateInventory();
        if (initialized) RewardedAdPreloader.destroy(GAMES_PRELOAD_ID);
        gamesPreloadStarted = false;
        gamesConsentUpdating = true;
        UserMessagingPlatform.showPrivacyOptionsForm(activity, error -> {
            gamesConsentUpdating = false;
            startGamesPreloading();
            AppOpenManager.onConsentChanged();
        });
    }

    public static boolean isGamesAdShowing() { return gamesAdShowing; }
    public static boolean isThemeAdShowing() {
        return themeAdShowing || net.smartlogic.unitconverter.theme.ThemeRewardCoordinator.isBusy();
    }

    /** A separate reward route; inventory never calls game or ad-free reward handlers. */
    public boolean showThemeAd(Activity activity, BooleanSupplier stillEligible,
                               LongConsumer onEarned, java.util.function.Consumer<Boolean> onClosed) {
        if (themeAdShowing || gamesAdShowing || AppOpenManager.isShowingAd() || InAppReview.isActive()
                || activity.isFinishing() || activity.isDestroyed()) return false;
        themeAdShowing = true;
        java.lang.ref.WeakReference<Activity> host = new java.lang.ref.WeakReference<>(activity);
        final boolean[] done = {false};
        final boolean[] presented = {false};
        Runnable fail = () -> {
            if (done[0]) return;
            done[0] = true;
            themeAdShowing = false;
            onClosed.accept(true);
        };
        Runnable timeout = () -> { if (!presented[0]) fail.run(); };
        main.postDelayed(timeout, 30_000);
        Runnable load = () -> {
            if (done[0]) return;
            if (!canRequestAds() || !stillEligible.getAsBoolean()) { fail.run(); return; }
            onSdkReady(() -> {
                if (done[0]) return;
                if (!canRequestAds() || !stillEligible.getAsBoolean()) { fail.run(); return; }
                RewardedAd.load(new AdRequest.Builder(gamesAdUnit()).build(), new AdLoadCallback<RewardedAd>() {
                    @Override public void onAdFailedToLoad(@NonNull LoadAdError error) { main.post(fail); }
                    @Override public void onAdLoaded(@NonNull RewardedAd ad) {
                        main.post(() -> {
                            Activity target = host.get();
                            if (done[0]) return;
                            if (target == null || target.isFinishing() || target.isDestroyed()
                                    || !canRequestAds() || !stillEligible.getAsBoolean()) { fail.run(); return; }
                            java.util.concurrent.atomic.AtomicBoolean earned = new java.util.concurrent.atomic.AtomicBoolean();
                            ad.setAdEventCallback(new RewardedAdEventCallback() {
                                @Override public void onAdDismissedFullScreenContent() {
                                    main.post(() -> {
                                        if (done[0]) return;
                                        done[0] = true;
                                        themeAdShowing = false;
                                        main.removeCallbacks(timeout);
                                        onClosed.accept(false);
                                    });
                                }
                                @Override public void onAdFailedToShowFullScreenContent(@NonNull FullScreenContentError error) {
                                    main.post(fail);
                                }
                            });
                            try {
                                presented[0] = true;
                                main.removeCallbacks(timeout);
                                ad.show(target, reward -> {
                                    long rewardTime = System.currentTimeMillis();
                                    if (earned.compareAndSet(false, true)) main.post(() -> onEarned.accept(rewardTime));
                                });
                            } catch (RuntimeException error) { fail.run(); }
                        });
                    }
                });
            });
        };
        if (gamesConsentUpdating) { fail.run(); return true; }
        if (consentRefreshFinished) load.run();
        else prepareGamesAds(activity, stillEligible, () -> {
            if (!gamesConsentUpdating && consentRefreshFinished) load.run();
        });
        return true;
    }

    private static final long MEASURE_AD_MAX_AGE_MS = 4 * 60 * 60 * 1000L;
    private InterstitialAd measureAd;
    private long measureAdLoadedAt;
    private boolean measureAdLoading;
    private boolean measureAdShownThisSession;

    private String measureAdUnit() {
        return BuildConfig.DEBUG ? "ca-app-pub-3940256099942544/1033173712"
                : context.getString(R.string.am_interstitial_ad_unit);
    }

    /**
     * One video-capable interstitial per session, on entering a Measure tool. The ad is requested on
     * first entry and shown on the next one, so it never interrupts a tool that is already in use.
     */
    public void maybeShowMeasureAd(Activity activity) {
        if (measureAdShownThisSession || measureAdLoading || !canRequestAds() || gamesConsentUpdating
                || gamesAdShowing || isThemeAdShowing() || AppOpenManager.isShowingAd() || InAppReview.isActive()
                || activity.isFinishing() || activity.isDestroyed() || !isValidAdUnitId(measureAdUnit())) return;
        if (measureAd != null && android.os.SystemClock.elapsedRealtime() - measureAdLoadedAt > MEASURE_AD_MAX_AGE_MS) {
            measureAd = null;
        }
        if (measureAd != null) {
            InterstitialAd ad = measureAd;
            measureAd = null;
            measureAdShownThisSession = true;
            ad.setAdEventCallback(new InterstitialAdEventCallback() { });
            try { ad.show(activity); } catch (RuntimeException ignored) { }
            return;
        }
        if (!AdPolicy.allowRequest(context)) return;
        measureAdLoading = true;
        onSdkReady(() -> InterstitialAd.load(new AdRequest.Builder(measureAdUnit()).build(), new AdLoadCallback<InterstitialAd>() {
            @Override public void onAdFailedToLoad(@NonNull LoadAdError error) { main.post(() -> measureAdLoading = false); }
            @Override public void onAdLoaded(@NonNull InterstitialAd ad) {
                main.post(() -> {
                    measureAd = ad;
                    measureAdLoadedAt = android.os.SystemClock.elapsedRealtime();
                    measureAdLoading = false;
                });
            }
        }));
    }

    /** Only the earned callback unlocks content; dismissal and no-fill never grant a set. */
    public boolean showNewSetAd(Activity activity, Runnable onEarned, Runnable onClosed) {
        if (!initialized || !canRequestAds() || gamesConsentUpdating || gamesAdShowing || isThemeAdShowing() || AppOpenManager.isShowingAd() || InAppReview.isActive()
                || activity.isFinishing() || activity.isDestroyed()) return false;
        RewardedAd ad = RewardedAdPreloader.pollAd(GAMES_PRELOAD_ID);
        if (ad == null) { startGamesPreloading(); return false; }
        gamesAdShowing = true;
        ad.setAdEventCallback(new RewardedAdEventCallback() {
            private boolean closed;
            private void close() {
                if (closed) return;
                closed = true;
                gamesAdShowing = false;
                main.post(onClosed);
            }
            @Override public void onAdDismissedFullScreenContent() { close(); }
            @Override public void onAdFailedToShowFullScreenContent(@NonNull FullScreenContentError error) { close(); }
        });
        try {
            java.util.concurrent.atomic.AtomicBoolean earned = new java.util.concurrent.atomic.AtomicBoolean();
            ad.show(activity, reward -> {
                if (earned.compareAndSet(false, true)) main.post(onEarned);
            });
            return true;
        } catch (RuntimeException error) {
            gamesAdShowing = false;
            return false;
        }
    }
}
