package net.smartlogic.unitconverter.helper;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import androidx.annotation.NonNull;

import net.smartlogic.unitconverter.R;

/** One place that builds share messages, so every share carries the app's Play Store link. */
public final class ShareHelper {
    public static final String SURFACE_APP = "share_app";
    public static final String SURFACE_CALCULATOR = "calculator";
    public static final String SURFACE_UNIT = "unit_converter";
    public static final String SURFACE_CURRENCY = "currency_converter";
    public static final String SURFACE_EMI = "emi";
    public static final String SURFACE_INVESTMENT = "investment";
    public static final String SURFACE_AGE = "age";

    private ShareHelper() {}

    /** Play Store link with a referrer, so Play Console can count installs that came from shares. */
    @NonNull
    public static String playLink(@NonNull Context context, @NonNull String surface) {
        return context.getString(R.string.url_app_link) + "&referrer="
                + Uri.encode("utm_source=app_share&utm_medium=" + surface);
    }

    /** The result text followed by a short line about the app and its link. */
    @NonNull
    public static String withAppLink(@NonNull Context context, @NonNull String text, @NonNull String surface) {
        return text + "\n\n" + context.getString(R.string.share_result_footer,
                context.getString(R.string.brand_name)) + "\n" + playLink(context, surface);
    }

    @NonNull
    public static String appMessage(@NonNull Context context) {
        return context.getString(R.string.note_share_body, context.getString(R.string.brand_name),
                playLink(context, SURFACE_APP));
    }

    /** Shares a result with the app's link appended. */
    public static void shareResult(@NonNull Context context, @NonNull String text, @NonNull String surface) {
        UsageAnalytics.event("share_opened", "content_type", surface);
        send(context, withAppLink(context, text, surface), null);
    }

    public static void shareApp(@NonNull Context context) {
        UsageAnalytics.event("share_opened", "content_type", "app");
        send(context, appMessage(context),
                context.getString(R.string.share_app_subject, context.getString(R.string.brand_name)));
    }

    private static void send(@NonNull Context context, @NonNull String text, String subject) {
        Intent intent = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
        if (subject != null) intent.putExtra(Intent.EXTRA_SUBJECT, subject);
        Intent chooser = Intent.createChooser(intent, context.getString(R.string.share));
        if (!(context instanceof Activity)) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(chooser);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, R.string.emi_share_error, Toast.LENGTH_LONG).show();
        }
    }
}
