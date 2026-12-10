package com.example.presupuestariov2.ui.controladores.base;

import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.presupuestariov2.ui.viewmodels.state.UiStatus;

// Clase base de casi todos los fragments (herencia): cada uno implementa setupViews y observeViewModel
public abstract class BaseFragment extends Fragment {

    // Método abstracto: cada fragment enlaza sus vistas
    protected abstract void setupViews(View root);

    // Método abstracto: cada fragment observa los LiveData de su ViewModel
    protected abstract void observeViewModel();

    // Muestra cargando, contenido, vacío o error según el UiStatus
    protected void renderStatus(UiStatus state, ProgressBar loading, View content,
                                TextView emptyView, String emptyText) {
        if (state == null) return;
        try {
            if (loading != null) {
                loading.setVisibility(state == UiStatus.LOADING ? View.VISIBLE : View.GONE);
            }
            if (content != null) {
                content.setVisibility(state == UiStatus.LOADING ? View.GONE : View.VISIBLE);
            }
            if (emptyView != null) {
                boolean showEmpty = state == UiStatus.EMPTY;
                emptyView.setVisibility(showEmpty ? View.VISIBLE : View.GONE);
                if (showEmpty && emptyText != null) {
                    emptyView.setText(emptyText);
                }
            }
        } catch (Exception e) {
            showError("No se pudo actualizar la vista.");
        }
    }

    // Muestra un mensaje de error
    protected void showError(String message) {
        try {
            if (getContext() != null && message != null) {
                Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show();
            }
        } catch (Exception ignored) {
        }
    }

    // Ciclo de vida: con la vista creada llama a setupViews y después a observeViewModel
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setupViews(view);
        observeViewModel();
    }
}
