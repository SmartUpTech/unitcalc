package net.smartlogic.unitconverter.fragment;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.activity.MainActivity;
import net.smartlogic.unitconverter.adapter.CalculatorCatalogAdapter;
import net.smartlogic.unitconverter.adapter.FavoriteMenu;
import net.smartlogic.unitconverter.helper.FavoritesRepository;
import net.smartlogic.unitconverter.model.CalculatorCatalog;
import net.smartlogic.unitconverter.theme.ThemeApplier;
import net.smartlogic.unitconverter.theme.ThemeManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** A grid of favourite tools for quick selection, and search across every tool. */
public class ExploreFragment extends Fragment {

    private static final int COLUMNS = 4;

    private FavoritesRepository repository;
    private CalculatorCatalogAdapter results;
    private final TileAdapter tiles = new TileAdapter();
    private EditText search;
    private View favoritesTitle, favoritesEmpty;
    private RecyclerView grid, list;

    public static ExploreFragment newInstance() {
        return new ExploreFragment();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_explore, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        repository = FavoritesRepository.getInstance(requireContext());
        search = view.findViewById(R.id.explore_search);
        favoritesTitle = view.findViewById(R.id.explore_favorites_title);
        favoritesEmpty = view.findViewById(R.id.explore_favorites_empty);
        grid = view.findViewById(R.id.rv_explore_favorites);
        list = view.findViewById(R.id.rv_explore);

        results = new CalculatorCatalogAdapter(repository, new CalculatorCatalogAdapter.Listener() {
            @Override public void onEntryClick(@NonNull CalculatorCatalog.Entry entry) {
                open(entry);
            }

            @Override public void onFavoriteToggled(@NonNull CalculatorCatalog.Entry entry, boolean isFavorite) {
                // Posted so the tapped row finishes its own update first.
                list.post(() -> { if (getView() != null) refresh(); });
            }
        }, true);
        grid.setLayoutManager(new GridLayoutManager(getContext(), COLUMNS));
        grid.setAdapter(tiles);
        new ItemTouchHelper(new Reorder()).attachToRecyclerView(grid);
        list.setLayoutManager(new LinearLayoutManager(getContext()));
        list.setAdapter(results);

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) { refresh(); }
        });
        refresh();
        applyTheme(view);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (getView() != null) refresh();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && getView() != null) {
            refresh();
            applyTheme(getView());
        }
    }

    private void applyTheme(@NonNull View view) {
        ThemeApplier.apply(view);
        search.setHintTextColor(ThemeManager.get().secondaryContentColor());
        search.setTextColor(ThemeManager.get().primaryContentColor());
        tiles.notifyDataSetChanged();
    }

    private void open(@NonNull CalculatorCatalog.Entry entry) {
        if (getActivity() instanceof MainActivity main) main.navigateToEntry(entry);
    }

    /** Favourites show until something is typed; then matching tools replace them. */
    private void refresh() {
        String query = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        boolean searching = !query.isEmpty();
        List<CalculatorCatalog.Entry> starred = repository.getFavorites(), matches = new ArrayList<>();
        if (starred.size() > FavoritesRepository.MAX_FAVORITES) {
            starred = starred.subList(0, FavoritesRepository.MAX_FAVORITES);
        }
        for (CalculatorCatalog.Entry entry : CalculatorCatalog.getFavoriteEligibleEntries()) {
            if (searching && CalculatorCatalog.displayTitle(requireContext(), entry)
                    .toLowerCase(Locale.getDefault()).contains(query)) matches.add(entry);
        }
        tiles.submit(starred);
        results.submit(matches);
        favoritesTitle.setVisibility(searching ? View.GONE : View.VISIBLE);
        grid.setVisibility(searching ? View.GONE : View.VISIBLE);
        favoritesEmpty.setVisibility(!searching && starred.isEmpty() ? View.VISIBLE : View.GONE);
        list.setVisibility(searching ? View.VISIBLE : View.INVISIBLE);
    }

    /** Moves a favourite and remembers the new arrangement. */
    private void move(int from, int to) {
        if (from < 0 || to < 0 || to >= tiles.entries.size() || from == to) return;
        tiles.move(from, to);
        saveOrder();
    }

    private void saveOrder() {
        List<String> ids = new ArrayList<>();
        for (CalculatorCatalog.Entry entry : tiles.entries) ids.add(entry.id);
        repository.setOrder(ids);
    }

    private void showMenu(@NonNull View tile, @NonNull CalculatorCatalog.Entry entry) {
        FavoriteMenu.show(tile, repository, entry, () -> { if (getView() != null) refresh(); });
    }

    /**
     * Long press lifts a tile: dragging it reorders the favourites, letting go without moving
     * opens its menu.
     */
    private final class Reorder extends ItemTouchHelper.SimpleCallback {
        private RecyclerView.ViewHolder lifted;
        private boolean moved;

        Reorder() {
            super(ItemTouchHelper.UP | ItemTouchHelper.DOWN | ItemTouchHelper.START | ItemTouchHelper.END, 0);
        }

        @Override
        public void onSelectedChanged(@Nullable RecyclerView.ViewHolder holder, int actionState) {
            super.onSelectedChanged(holder, actionState);
            if (actionState != ItemTouchHelper.ACTION_STATE_DRAG || holder == null) return;
            lifted = holder;
            moved = false;
            holder.itemView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        }

        @Override
        public void onChildDraw(@NonNull android.graphics.Canvas canvas, @NonNull RecyclerView recyclerView,
                                @NonNull RecyclerView.ViewHolder holder, float dX, float dY,
                                int actionState, boolean active) {
            super.onChildDraw(canvas, recyclerView, holder, dX, dY, actionState, active);
            int slop = ViewConfiguration.get(recyclerView.getContext()).getScaledTouchSlop();
            if (active && Math.hypot(dX, dY) > slop) moved = true;
        }

        @Override
        public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder holder,
                              @NonNull RecyclerView.ViewHolder target) {
            int from = holder.getBindingAdapterPosition(), to = target.getBindingAdapterPosition();
            if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) return false;
            tiles.move(from, to);
            return true;
        }

        @Override
        public void clearView(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder holder) {
            super.clearView(recyclerView, holder);
            if (lifted != holder) return;
            lifted = null;
            int position = holder.getBindingAdapterPosition();
            if (position == RecyclerView.NO_POSITION || getView() == null) return;
            if (moved) saveOrder();
            else showMenu(holder.itemView, tiles.entries.get(position));
        }

        @Override
        public void onSwiped(@NonNull RecyclerView.ViewHolder holder, int direction) { }
    }

    private static final class TileHolder extends RecyclerView.ViewHolder {
        final List<Integer> actions = new ArrayList<>();

        TileHolder(@NonNull View view) {
            super(view);
        }
    }

    private final class TileAdapter extends RecyclerView.Adapter<TileHolder> {
        private final List<CalculatorCatalog.Entry> entries = new ArrayList<>();

        void move(int from, int to) {
            entries.add(to, entries.remove(from));
            notifyItemMoved(from, to);
        }

        void submit(@NonNull List<CalculatorCatalog.Entry> favorites) {
            entries.clear();
            entries.addAll(favorites);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public TileHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_explore_tile, parent, false);
            return new TileHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull TileHolder holder, int position) {
            CalculatorCatalog.Entry entry = entries.get(position);
            View view = holder.itemView;
            ((ImageView) view.findViewById(R.id.catalog_icon)).setImageResource(entry.iconRes);
            ((TextView) view.findViewById(R.id.catalog_title))
                    .setText(CalculatorCatalog.displayTitle(view.getContext(), entry));
            ThemeApplier.apply(view);
            View tile = view.findViewById(R.id.explore_tile);
            tile.setOnClickListener(v -> open(entry));
            bindActions(holder, tile, entry);
        }

        /** Screen reader equivalents of dragging and of the long-press menu. */
        private void bindActions(@NonNull TileHolder holder, @NonNull View tile,
                                 @NonNull CalculatorCatalog.Entry entry) {
            for (int id : holder.actions) ViewCompat.removeAccessibilityAction(tile, id);
            holder.actions.clear();
            holder.actions.add(ViewCompat.addAccessibilityAction(tile, getString(R.string.move_favorite_earlier),
                    (v, args) -> {
                        TileAdapter.this.shift(holder, -1);
                        return true;
                    }));
            holder.actions.add(ViewCompat.addAccessibilityAction(tile, getString(R.string.move_favorite_later),
                    (v, args) -> {
                        TileAdapter.this.shift(holder, 1);
                        return true;
                    }));
            holder.actions.add(ViewCompat.addAccessibilityAction(tile, getString(R.string.remove_from_favorites),
                    (v, args) -> {
                        repository.setFavorite(entry.id, false);
                        refresh();
                        return true;
                    }));
        }

        private void shift(@NonNull TileHolder holder, int step) {
            int from = holder.getBindingAdapterPosition();
            if (from != RecyclerView.NO_POSITION) ExploreFragment.this.move(from, from + step);
        }

        @Override
        public int getItemCount() {
            return entries.size();
        }
    }
}
