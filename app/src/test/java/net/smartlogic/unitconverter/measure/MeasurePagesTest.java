package net.smartlogic.unitconverter.measure;

import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.viewpager2.widget.ViewPager2;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.helper.DatabaseHelper;
import net.smartlogic.unitconverter.measure.guide.GuideActivity;
import net.smartlogic.unitconverter.measure.guide.GuideContent;
import net.smartlogic.unitconverter.measure.projects.ProjectStore;
import net.smartlogic.unitconverter.measure.projects.ProjectsActivity;
import net.smartlogic.unitconverter.model.CalculatorCatalog;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class MeasurePagesTest {
    private static void settle() throws InterruptedException {
        CountDownLatch done = new CountDownLatch(1);
        DatabaseHelper.executeHistoryWork(done::countDown);
        assertTrue(done.await(5, TimeUnit.SECONDS));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static boolean shows(View view, String text) {
        if (view instanceof TextView label && label.getText().toString().contains(text)) return true;
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) if (shows(group.getChildAt(i), text)) return true;
        }
        return false;
    }

    @Test public void guidePagerCoversEveryEntry() {
        var controller = Robolectric.buildActivity(GuideActivity.class,
                GuideActivity.all(RuntimeEnvironment.getApplication())).setup();
        ViewPager2 pager = controller.get().findViewById(R.id.guide_pager);
        assertEquals(GuideContent.ENTRIES.length, pager.getAdapter().getItemCount());
        controller.pause().stop().destroy();
    }

    @Test public void toolHelpShowsOnePage() {
        Intent intent = GuideActivity.forTool(RuntimeEnvironment.getApplication(), CalculatorCatalog.ID_LEVEL);
        var controller = Robolectric.buildActivity(GuideActivity.class, intent).setup();
        ViewPager2 pager = controller.get().findViewById(R.id.guide_pager);
        assertEquals(1, pager.getAdapter().getItemCount());
        controller.pause().stop().destroy();
    }

    @Test public void projectListAndDetailShowStoredData() throws InterruptedException {
        var context = RuntimeEnvironment.getApplication();
        ProjectStore store = new ProjectStore(context);
        long id = store.create("Balcony");
        store.addItem(id, CalculatorCatalog.ID_PYTHAGORAS, "a 3, b 4", "c = 5", null, "exact");

        var list = Robolectric.buildActivity(ProjectsActivity.class, ProjectsActivity.list(context)).setup();
        settle();
        assertTrue(shows(list.get().findViewById(android.R.id.content), "Balcony"));
        list.pause().stop().destroy();

        var detail = Robolectric.buildActivity(ProjectsActivity.class,
                ProjectsActivity.list(context).putExtra("project_id", id)).setup();
        settle();
        View root = detail.get().findViewById(android.R.id.content);
        assertTrue(shows(root, "c = 5"));
        assertTrue(shows(root, "Confidence exact"));
        detail.pause().stop().destroy();
    }
}
