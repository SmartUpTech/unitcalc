package net.smartlogic.unitconverter.helper;

import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Toast;

import androidx.annotation.NonNull;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.model.CalculatorCatalog;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class FavoritesRepository {

    private static final String PREFS_NAME = "favorites_prefs";
    private static final String KEY_IDS = "favorite_calculator_ids";
    /** The user's arrangement. {@link #KEY_IDS} still decides what is a favourite. */
    private static final String KEY_ORDER = "favorite_calculator_order";
    private static final String SEPARATOR = ",";
    /** The Explore grid holds two rows of four. */
    public static final int MAX_FAVORITES = 8;

    private static FavoritesRepository instance;

    private final SharedPreferences preferences;

    private FavoritesRepository(@NonNull Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    @NonNull
    public static synchronized FavoritesRepository getInstance(@NonNull Context context) {
        if (instance == null) {
            instance = new FavoritesRepository(context);
        }
        return instance;
    }

    @NonNull
    public Set<String> getFavoriteIds() {
        return new HashSet<>(preferences.getStringSet(KEY_IDS, Collections.emptySet()));
    }

    /**
     * Favourite tools in the user's order. Favourites saved before ordering existed follow in
     * catalog order. Ids of removed tools are left out.
     */
    @NonNull
    public List<CalculatorCatalog.Entry> getFavorites() {
        Set<String> ids = getFavoriteIds();
        Set<String> ordered = new LinkedHashSet<>();
        for (String id : preferences.getString(KEY_ORDER, "").split(SEPARATOR)) {
            if (ids.contains(id)) ordered.add(id);
        }
        for (CalculatorCatalog.Entry entry : CalculatorCatalog.getFavoriteEligibleEntries()) {
            if (ids.contains(entry.id)) ordered.add(entry.id);
        }
        List<CalculatorCatalog.Entry> entries = new ArrayList<>();
        for (String id : ordered) {
            CalculatorCatalog.Entry entry = CalculatorCatalog.getById(id);
            if (entry != null && entry.isFavoriteEligible()) entries.add(entry);
        }
        return entries;
    }

    /** Puts these favourites first, in this order; any others keep their places after them. */
    public void setOrder(@NonNull List<String> first) {
        Set<String> ordered = new LinkedHashSet<>(first);
        for (CalculatorCatalog.Entry entry : getFavorites()) ordered.add(entry.id);
        preferences.edit().putString(KEY_ORDER, String.join(SEPARATOR, ordered)).apply();
    }

    public boolean isFavorite(@NonNull String calculatorId) {
        return getFavoriteIds().contains(calculatorId);
    }

    /** True when another favourite would not fit. Ids of removed tools do not count. */
    public boolean isFull() {
        return getFavorites().size() >= MAX_FAVORITES;
    }

    /** A new favourite goes to the end of the arrangement. */
    public void setFavorite(@NonNull String calculatorId, boolean favorite) {
        Set<String> ids = getFavoriteIds();
        List<String> order = new ArrayList<>();
        for (CalculatorCatalog.Entry entry : getFavorites()) order.add(entry.id);
        order.remove(calculatorId);
        if (favorite) {
            ids.add(calculatorId);
            order.add(calculatorId);
        } else {
            ids.remove(calculatorId);
        }
        preferences.edit().putStringSet(KEY_IDS, ids)
                .putString(KEY_ORDER, String.join(SEPARATOR, order)).apply();
    }

    public boolean toggleFavorite(@NonNull String calculatorId) {
        boolean next = !isFavorite(calculatorId);
        setFavorite(calculatorId, next);
        return next;
    }

    /** Toggles from a screen. Says why and returns false when the grid is already full. */
    public boolean toggleFromUser(@NonNull Context context, @NonNull String calculatorId) {
        if (!isFavorite(calculatorId) && isFull()) {
            Toast.makeText(context, context.getString(R.string.explore_favorites_full, MAX_FAVORITES),
                    Toast.LENGTH_SHORT).show();
            return false;
        }
        toggleFavorite(calculatorId);
        return true;
    }
}
