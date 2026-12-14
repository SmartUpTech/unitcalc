package net.smartlogic.unitconverter.fragment;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.activity.MainActivity;
import net.smartlogic.unitconverter.adapter.CalculatorCatalogAdapter;
import net.smartlogic.unitconverter.helper.FavoritesRepository;
import net.smartlogic.unitconverter.model.CalculatorCatalog;
import net.smartlogic.unitconverter.theme.ThemeApplier;
import net.smartlogic.unitconverter.theme.ThemeManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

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
        Set<String> ids = repository.getFavoriteIds();
        List<CalculatorCatalog.Entry> starred = new ArrayList<>(), matches = new ArrayList<>();
        for (CalculatorCatalog.Entry entry : CalculatorCatalog.getFavoriteEligibleEntries()) {
            if (ids.contains(entry.id) && starred.size() < FavoritesRepository.MAX_FAVORITES) starred.add(entry);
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

    private final class TileAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private final List<CalculatorCatalog.Entry> entries = new ArrayList<>();

        void submit(@NonNull List<CalculatorCatalog.Entry> favorites) {
            entries.clear();
            entries.addAll(favorites);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_explore_tile, parent, false);
            return new RecyclerView.ViewHolder(view) { };
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            CalculatorCatalog.Entry entry = entries.get(position);
            View view = holder.itemView;
            ((ImageView) view.findViewById(R.id.catalog_icon)).setImageResource(entry.iconRes);
            ((TextView) view.findViewById(R.id.catalog_title))
                    .setText(CalculatorCatalog.displayTitle(view.getContext(), entry));
            ThemeApplier.apply(view);
            view.findViewById(R.id.explore_tile).setOnClickListener(v -> open(entry));
        }

        @Override
        public int getItemCount() {
            return entries.size();
        }
    }
}
