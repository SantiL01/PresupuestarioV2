package com.example.presupuestariov2.ui.controladores;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.presupuestariov2.R;
import com.example.presupuestariov2.data.modelos.Budget;
import com.example.presupuestariov2.ui.adaptadores.BudgetAdapter;
import com.example.presupuestariov2.ui.adaptadores.NuevoItemAdapter;
import com.example.presupuestariov2.ui.controladores.base.BaseFragment;
import com.example.presupuestariov2.ui.viewmodels.PresupuestoDetalleViewModel;
import com.example.presupuestariov2.ui.viewmodels.state.UiStatus;
import com.example.presupuestariov2.utils.FormatUtils;
import com.example.presupuestariov2.utils.PdfExporter;

// Pantalla de detalle de un presupuesto (capa Vista). Hereda de BaseFragment
public class PresupuestoDetalleFragment extends BaseFragment {

    private static final String TAG = "UI_PresupuestoDetalle";
    private static final String ARG_BUDGET_ID = "budget_id";

    private PresupuestoDetalleViewModel viewModel;
    private NuevoItemAdapter itemsAdapter;
    private long budgetDbId;

    private ProgressBar pbLoading;
    private View contentDetalle, footerDetalle;
    private TextView tvTitulo, tvCodigo, tvEstado, tvFecha, tvCliente, tvCobroPagado,
            tvDescripcionLabel, tvDescripcion, tvTotal, tvEmpty;
    private Button btnExportarPdf, btnEditar;

    public PresupuestoDetalleFragment() {}

    // Crea el fragment pasándole el id del presupuesto en un Bundle
    public static PresupuestoDetalleFragment newInstance(long budgetDbId) {
        PresupuestoDetalleFragment f = new PresupuestoDetalleFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_BUDGET_ID, budgetDbId);
        f.setArguments(args);
        return f;
    }

    // Ciclo de vida: infla el layout del fragment
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_presupuesto_detalle, container, false);
    }

    // Enlaza las vistas y los botones (editar, PDF)
    @Override
    protected void setupViews(View root) {
        Log.d(TAG, "setupViews");
        try {
            budgetDbId = getArguments() != null ? getArguments().getLong(ARG_BUDGET_ID, 0) : 0;

            pbLoading = root.findViewById(R.id.pbLoading);
            contentDetalle = root.findViewById(R.id.contentDetalle);
            footerDetalle = root.findViewById(R.id.footerDetalle);
            tvTitulo = root.findViewById(R.id.tvDetalleTitulo);
            tvCodigo = root.findViewById(R.id.tvCodigo);
            tvEstado = root.findViewById(R.id.tvEstado);
            tvFecha = root.findViewById(R.id.tvFecha);
            tvCliente = root.findViewById(R.id.tvCliente);
            tvCobroPagado = root.findViewById(R.id.tvCobroPagado);
            tvDescripcionLabel = root.findViewById(R.id.tvDescripcionLabel);
            tvDescripcion = root.findViewById(R.id.tvDescripcion);
            tvTotal = root.findViewById(R.id.tvTotalDetalle);
            tvEmpty = root.findViewById(R.id.tvEmpty);
            btnExportarPdf = root.findViewById(R.id.btnExportarPdf);
            btnEditar = root.findViewById(R.id.btnEditar);

            RecyclerView rvItems = root.findViewById(R.id.rvItemsDetalle);
            rvItems.setLayoutManager(new LinearLayoutManager(getContext()));
            itemsAdapter = new NuevoItemAdapter(null, false);
            rvItems.setAdapter(itemsAdapter);

            root.findViewById(R.id.btnVolver).setOnClickListener(v ->
                    requireActivity().getSupportFragmentManager().popBackStack());
            btnExportarPdf.setOnClickListener(v ->
                    viewModel.exportPdf(requireContext().getApplicationContext()));
            btnEditar.setOnClickListener(v -> {
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).openBudgetEditor(budgetDbId);
                }
            });
            tvCliente.setOnClickListener(v -> {
                Budget b = viewModel.getBudget().getValue();
                if (b != null && getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).openClientDetail(b.getClientId());
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "setupViews error", e);
        }
    }

    // Observa los LiveData del ViewModel y muestra el presupuesto
    @Override
    protected void observeViewModel() {
        viewModel = new ViewModelProvider(this).get(PresupuestoDetalleViewModel.class);

        viewModel.getBudget().observe(getViewLifecycleOwner(), b -> {
            if (b == null) return;
            tvTitulo.setText("Presupuesto " + b.getId());
            tvCodigo.setText(b.getId());
            tvEstado.setText(BudgetAdapter.statusText(b.getStatus()));
            tvEstado.setTextColor(ContextCompat.getColor(requireContext(),
                    BudgetAdapter.statusColor(b.getStatus())));
            tvFecha.setText(b.getDate());
            tvCliente.setText(b.getClientName());
            boolean hasDesc = b.getDescripcionServicio() != null && !b.getDescripcionServicio().trim().isEmpty();
            tvDescripcionLabel.setVisibility(hasDesc ? View.VISIBLE : View.GONE);
            tvDescripcion.setVisibility(hasDesc ? View.VISIBLE : View.GONE);
            tvDescripcion.setText(b.getDescripcionServicio());
            itemsAdapter.setItems(b.getItems());
            tvTotal.setText(FormatUtils.money(b.getTotalAmount()));
        });

        viewModel.getPaid().observe(getViewLifecycleOwner(), paid ->
                tvCobroPagado.setVisibility(Boolean.TRUE.equals(paid) ? View.VISIBLE : View.GONE));

        viewModel.getStatus().observe(getViewLifecycleOwner(), state -> {
            renderStatus(state, pbLoading, contentDetalle, tvEmpty, "El presupuesto ya no existe.");
            if (state == UiStatus.EMPTY) contentDetalle.setVisibility(View.GONE);
            footerDetalle.setVisibility(state == UiStatus.SUCCESS ? View.VISIBLE : View.GONE);
        });

        viewModel.getExporting().observe(getViewLifecycleOwner(), exporting -> {
            boolean busy = Boolean.TRUE.equals(exporting);
            btnExportarPdf.setEnabled(!busy);
            btnExportarPdf.setText(busy ? "Exportando..." : "Exportar PDF");
        });

        viewModel.getPdfUri().observe(getViewLifecycleOwner(), uri -> {
            if (uri == null) return;
            PdfExporter.showExportedDialog(requireContext(), uri);
            viewModel.consumePdfUri();
        });

        viewModel.getErrorMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null && !msg.isEmpty()) showError(msg);
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        // Se recarga al volver de la edición
        if (viewModel != null) viewModel.load(budgetDbId);
    }

    // Ciclo de vida: se sueltan las vistas para no perder memoria
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        itemsAdapter = null;
        pbLoading = null;
        contentDetalle = null;
        footerDetalle = null;
        tvTitulo = null;
        tvCodigo = null;
        tvEstado = null;
        tvFecha = null;
        tvCliente = null;
        tvCobroPagado = null;
        tvDescripcionLabel = null;
        tvDescripcion = null;
        tvTotal = null;
        tvEmpty = null;
        btnExportarPdf = null;
        btnEditar = null;
    }
}
