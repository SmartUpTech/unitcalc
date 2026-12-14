package net.smartlogic.unitconverter.fragment;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.ConcatAdapter;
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

/** Search every tool, with the user's favourites first for quick selection. */
public class ExploreFragment extends Fragment {

    private FavoritesRepository repository;
    private CalculatorCatalogAdapter favorites, all;
    private TextRow favoritesHeader, favoritesEmpty, allHeader;
    private EditText search;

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
        RecyclerView list = view.findViewById(R.id.rv_explore);
        search = view.findViewById(R.id.explore_search);

        CalculatorCatalogAdapter.Listener listener = new CalculatorCatalogAdapter.Listener() {
            @Override public void onEntryClick(@NonNull CalculatorCatalog.Entry entry) {
                if (getActivity() instanceof MainActivity main) main.navigateToEntry(entry);
            }

            @Override public void onFavoriteToggled(@NonNull CalculatorCatalog.Entry entry, boolean isFavorite) {
                // Posted so the tapped row finishes its own update before the lists change.
                list.post(() -> { if (getView() != null) refresh(); });
            }
        };
        favorites = new CalculatorCatalogAdapter(repository, listener, true);
        all = new CalculatorCatalogAdapter(repository, listener, true);
        favoritesHeader = new TextRow(R.string.nav_favorites, true);
        favoritesEmpty = new TextRow(R.string.no_favorites, false);
        allHeader = new TextRow(R.string.explore_all_tools, true);
        list.setLayoutManager(new LinearLayoutManager(getContext()));
        list.setAdapter(new ConcatAdapter(favoritesHeader, favorites, favoritesEmpty, allHeader, all));

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) { refresh(); }
        });
        refresh();
        applyTheme(view);
    }

    private void applyTheme(@NonNull View view) {
        ThemeApplier.apply(view);
        search.setHintTextColor(ThemeManager.get().secondaryContentColor());
        search.setTextColor(ThemeManager.get().primaryContentColor());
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

    private void refresh() {
        String query = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        Set<String> ids = repository.getFavoriteIds();
        List<CalculatorCatalog.Entry> starred = new ArrayList<>(), matches = new ArrayList<>();
        for (CalculatorCatalog.Entry entry : CalculatorCatalog.getFavoriteEligibleEntries()) {
            String title = CalculatorCatalog.displayTitle(requireContext(), entry).toLowerCase(Locale.getDefault());
            if (!query.isEmpty() && !title.contains(query)) continue;
            matches.add(entry);
            if (ids.contains(entry.id)) starred.add(entry);
        }
        favorites.submit(starred);
        all.submit(matches);
        // While searching, an empty favourites block would only push the results down.
        favoritesHeader.show(query.isEmpty() || !starred.isEmpty());
        favoritesEmpty.show(query.isEmpty() && starred.isEmpty());
    }

    /** A single heading or hint row between the two tool lists. */
    private static final class TextRow extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @StringRes private final int text;
        private final boolean heading;
        private boolean visible = true;

        TextRow(@StringRes int text, boolean heading) {
            this.text = text;
            this.heading = heading;
        }

        void show(boolean show) {
            if (visible == show) return;
            visible = show;
            if (show) notifyItemInserted(0);
            else notifyItemRemoved(0);
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            TextView view = (TextView) LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_explore_text, parent, false);
            return new RecyclerView.ViewHolder(view) { };
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            TextView view = (TextView) holder.itemView;
            view.setText(text);
            view.setTag(heading ? "content_primary" : "content_secondary");
            ViewCompat.setAccessibilityHeading(view, heading);
            ThemeApplier.apply(view);
        }

        @Override
        public int getItemCount() {
            return visible ? 1 : 0;
        }

        @Override
        public int getItemViewType(int position) {
            return heading ? 1 : 2;
        }
    }
}
