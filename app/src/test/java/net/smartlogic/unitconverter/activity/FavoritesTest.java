package net.smartlogic.unitconverter.activity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.os.Looper;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.PopupMenu;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.app.AppConst;
import net.smartlogic.unitconverter.helper.FavoritesRepository;
import net.smartlogic.unitconverter.helper.Preferences;
import net.smartlogic.unitconverter.model.CalculatorCatalog;
import net.smartlogic.unitconverter.theme.ThemeManager;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, sdk = 34)
@LooperMode(LooperMode.Mode.PAUSED)
public class FavoritesTest {
    private Application app;
    private FavoritesRepository repository;

    @Before public void setUp() {
        app = RuntimeEnvironment.getApplication();
        Preferences.getInstance(app).getPreferences().edit().clear().commit();
        ThemeManager.init(app);
        AppConst.CURRENT_TAG = AppConst.TAG_CALC;
        repository = FavoritesRepository.getInstance(app);
        for (String id : ids()) repository.setFavorite(id, false);
    }

    private List<String> ids() {
        List<String> ids = new ArrayList<>();
        for (CalculatorCatalog.Entry entry : repository.getFavorites()) ids.add(entry.id);
        return ids;
    }

    @Test public void favouriteSavedForTheRemovedTimerIsIgnored() {
        repository.setFavorite(CalculatorCatalog.ID_BASIC, true);
        var saved = new java.util.HashSet<>(repository.getFavoriteIds());
        saved.add("timer");
        app.getSharedPreferences("favorites_prefs", android.content.Context.MODE_PRIVATE).edit()
                .putStringSet("favorite_calculator_ids", saved).commit();
        assertEquals(Arrays.asList(CalculatorCatalog.ID_BASIC), ids());
    }

    @Test public void newFavoritesGoLastAndTheArrangementIsKept() {
        repository.setFavorite(CalculatorCatalog.ID_AGE, true);
        repository.setFavorite(CalculatorCatalog.ID_BASIC, true);
        repository.setFavorite(CalculatorCatalog.ID_BMI, true);
        assertEquals(Arrays.asList(CalculatorCatalog.ID_AGE, CalculatorCatalog.ID_BASIC, CalculatorCatalog.ID_BMI), ids());
        repository.setOrder(Arrays.asList(CalculatorCatalog.ID_BMI, CalculatorCatalog.ID_AGE));
        assertEquals(Arrays.asList(CalculatorCatalog.ID_BMI, CalculatorCatalog.ID_AGE, CalculatorCatalog.ID_BASIC), ids());
        repository.setFavorite(CalculatorCatalog.ID_AGE, false);
        repository.setFavorite(CalculatorCatalog.ID_AGE, true);
        assertEquals(Arrays.asList(CalculatorCatalog.ID_BMI, CalculatorCatalog.ID_BASIC, CalculatorCatalog.ID_AGE), ids());
    }

    @Test public void everyToolScreenOffersTheHeart() {
        RuntimeEnvironment.setQualifiers("w360dp-h800dp-mdpi");
        var controller = Robolectric.buildActivity(MainActivity.class).setup().visible();
        try {
            MainActivity activity = controller.get();
            for (CalculatorCatalog.Entry entry : CalculatorCatalog.getFavoriteEligibleEntries()) {
                activity.navigateToEntry(entry);
                shadowOf(Looper.getMainLooper()).idle();
                Menu menu = menu(activity);
                MenuItem heart = menu.findItem(R.id.menu_favorite);
                assertTrue(entry.id, heart.isVisible());
                assertEquals(entry.id, app.getString(R.string.add_to_favorites), heart.getTitle().toString());
                activity.onOptionsItemSelected(heart);
                assertTrue(entry.id, repository.isFavorite(entry.id));
                assertEquals(entry.id, app.getString(R.string.remove_from_favorites),
                        menu(activity).findItem(R.id.menu_favorite).getTitle().toString());
                activity.onOptionsItemSelected(menu(activity).findItem(R.id.menu_favorite));
                assertFalse(entry.id, repository.isFavorite(entry.id));
            }
            for (String id : new String[]{"explore", "history"}) {
                activity.navigateToEntry(CalculatorCatalog.getById(id));
                shadowOf(Looper.getMainLooper()).idle();
                assertFalse(id, menu(activity).findItem(R.id.menu_favorite).isVisible());
            }
        } finally {
            controller.pause().stop().destroy();
        }
    }

    private static Menu menu(MainActivity activity) {
        Menu menu = new PopupMenu(activity, activity.findViewById(android.R.id.content)).getMenu();
        activity.onCreateOptionsMenu(menu);
        activity.onPrepareOptionsMenu(menu);
        return menu;
    }
}
