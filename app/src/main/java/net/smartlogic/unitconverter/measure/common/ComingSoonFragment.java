package net.smartlogic.unitconverter.measure.common;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Empty host used until a registered tool has its own screen. */
public final class ComingSoonFragment extends MeasureFragment {
    public static ComingSoonFragment create(String toolId) {
        ComingSoonFragment fragment = new ComingSoonFragment();
        Bundle args = new Bundle();
        args.putString("tool", toolId);
        fragment.setArguments(args);
        return fragment;
    }

    @Override @NonNull public String toolId() {
        return requireArguments().getString("tool", "");
    }

    @Override public int helpRes() {
        return 0;
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        return new View(requireContext());
    }
}
