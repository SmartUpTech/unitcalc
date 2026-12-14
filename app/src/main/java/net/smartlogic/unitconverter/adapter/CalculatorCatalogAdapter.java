package net.smartlogic.unitconverter.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.helper.FavoritesRepository;
import net.smartlogic.unitconverter.model.CalculatorCatalog;

import net.smartlogic.unitconverter.theme.CalculatorTheme;
import net.smartlogic.unitconverter.theme.ThemeApplier;
import net.smartlogic.unitconverter.theme.ThemeManager;

import java.util.ArrayList;
import java.util.List;

public class CalculatorCatalogAdapter extends RecyclerView.Adapter<CalculatorCatalogAdapter.Holder> {

    public interface Listener {
        void onEntryClick(@NonNull CalculatorCatalog.Entry entry);

        void onFavoriteToggled(@NonNull CalculatorCatalog.Entry entry, boolean isFavorite);
    }

    private final List<CalculatorCatalog.Entry> entries = new ArrayList<>();
    private final FavoritesRepository favoritesRepository;
    private final Listener listener;
    private final boolean showFavoriteButton;

    public CalculatorCatalogAdapter(@NonNull FavoritesRepository favoritesRepository,
                                    @NonNull Listener listener,
                                    boolean showFavoriteButton) {
        this.favoritesRepository = favoritesRepository;
        this.listener = listener;
        this.showFavoriteButton = showFavoriteButton;
    }

    public void submit(@NonNull List<CalculatorCatalog.Entry> newEntries) {
        entries.clear();
        entries.addAll(newEntries);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_calculator_catalog, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        CalculatorCatalog.Entry entry = entries.get(position);
        String title = CalculatorCatalog.displayTitle(holder.itemView.getContext(), entry);
        holder.title.setText(title);
        holder.icon.setImageResource(entry.iconRes);

        CalculatorTheme theme = ThemeManager.get();
        ThemeApplier.apply(holder.itemView);

        if (showFavoriteButton && entry.isFavoriteEligible()) {
            holder.favorite.setVisibility(View.VISIBLE);
            boolean isFavorite = favoritesRepository.isFavorite(entry.id);
            int tint = isFavorite ? theme.accentContentColor() : theme.secondaryContentColor();
            holder.favorite.setImageResource(isFavorite ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
            holder.favorite.setColorFilter(tint);
            holder.favorite.setSelected(isFavorite);
            holder.favorite.setContentDescription(holder.itemView.getContext().getString(R.string.history_metadata,
                    holder.itemView.getContext().getString(R.string.toggle_favorite), title));
            holder.favorite.setOnClickListener(v -> {
                if (!favoritesRepository.isFavorite(entry.id) && favoritesRepository.isFull()) {
                    Context context = v.getContext();
                    Toast.makeText(context, context.getString(R.string.explore_favorites_full,
                            FavoritesRepository.MAX_FAVORITES), Toast.LENGTH_SHORT).show();
                    return;
                }
                boolean next = favoritesRepository.toggleFavorite(entry.id);
                int row = holder.getBindingAdapterPosition();
                if (row != RecyclerView.NO_POSITION) notifyItemChanged(row);
                listener.onFavoriteToggled(entry, next);
            });
        } else {
            holder.favorite.setVisibility(View.GONE);
            holder.favorite.setOnClickListener(null);
        }

        holder.itemView.setOnClickListener(v -> listener.onEntryClick(entry));
    }

    @Override
    public int getItemCount() {
        return entries.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView title;
        final ImageButton favorite;

        Holder(@NonNull View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.catalog_icon);
            title = itemView.findViewById(R.id.catalog_title);
            favorite = itemView.findViewById(R.id.btn_favorite);
        }
    }
}
