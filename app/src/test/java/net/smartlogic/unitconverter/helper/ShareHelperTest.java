package net.smartlogic.unitconverter.helper;

import android.app.Application;
import android.content.Context;

import net.smartlogic.unitconverter.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class ShareHelperTest {
    @Test public void sharedResultsCarryTheTaggedPlayLink() {
        Context context = RuntimeEnvironment.getApplication();
        String text = ShareHelper.withAppLink(context, "5 km = 3.10686 mi", ShareHelper.SURFACE_UNIT);
        assertTrue(text.startsWith("5 km = 3.10686 mi\n\n"));
        assertTrue(text.contains(context.getString(R.string.url_app_link) + "&referrer="));
        assertTrue(text.contains("utm_medium%3Dunit_converter"));
        assertTrue(ShareHelper.appMessage(context).contains("utm_medium%3Dshare_app"));
    }
}
