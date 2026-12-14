package net.smartlogic.unitconverter.helper;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import com.google.android.play.core.appupdate.AppUpdateManager;
import com.google.android.play.core.appupdate.AppUpdateManagerFactory;
import com.google.android.play.core.appupdate.AppUpdateOptions;
import com.google.android.play.core.install.model.AppUpdateType;
import com.google.android.play.core.install.model.UpdateAvailability;

/** Flexible Play in-app update prompt for users on older versions, at most once every three days. */
public final class InAppUpdate {
    private static final String PREFS = "in_app_update";
    private static final String KEY_LAST_PROMPT = "last_prompt";
    private static final long INTERVAL_MS = 3L * 24 * 60 * 60 * 1000;
    private static boolean checkedThisProcess;

    private InAppUpdate() { }

    public static void check(Activity activity) {
        if (checkedThisProcess) return;
        checkedThisProcess = true;
        SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        if (now - prefs.getLong(KEY_LAST_PROMPT, 0) < INTERVAL_MS) return;
        try {
            AppUpdateManager manager = AppUpdateManagerFactory.create(activity.getApplicationContext());
            manager.getAppUpdateInfo().addOnSuccessListener(info -> {
                if (activity.isFinishing() || activity.isDestroyed()) return;
                if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
                        && info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)) {
                    prefs.edit().putLong(KEY_LAST_PROMPT, now).apply();
                    try {
                        manager.startUpdateFlow(info, activity, AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build());
                    } catch (RuntimeException ignored) { }
                }
            });
        } catch (RuntimeException ignored) { }
    }
}
