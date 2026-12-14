package net.smartlogic.unitconverter.adapter;

import android.view.Gravity;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.PopupMenu;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.helper.FavoritesRepository;
import net.smartlogic.unitconverter.model.CalculatorCatalog;

/** The long-press menu of a tool: add it to the favourites, or take it out. */
public final class FavoriteMenu {

    private FavoriteMenu() {
    }

    public static void show(@NonNull View anchor, @NonNull FavoritesRepository repository,
                            @NonNull CalculatorCatalog.Entry entry, @NonNull Runnable onChanged) {
        PopupMenu menu = new PopupMenu(anchor.getContext(), anchor, Gravity.END);
        menu.getMenu().add(repository.isFavorite(entry.id)
                ? R.string.remove_from_favorites : R.string.add_to_favorites);
        menu.setOnMenuItemClickListener(item -> {
            if (repository.toggleFromUser(anchor.getContext(), entry.id)) onChanged.run();
            return true;
        });
        menu.show();
    }
}
