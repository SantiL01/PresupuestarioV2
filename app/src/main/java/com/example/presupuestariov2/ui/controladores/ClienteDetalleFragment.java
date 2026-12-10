package com.example.presupuestariov2.ui.controladores;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.presupuestariov2.R;
import com.example.presupuestariov2.ui.adaptadores.BudgetAdapter;
import com.example.presupuestariov2.ui.controladores.base.BaseFragment;
import com.example.presupuestariov2.ui.viewmodels.ClienteDetalleViewModel;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Locale;

// Pantalla de ficha de cliente (capa Vista). Hereda de BaseFragment
public class ClienteDetalleFragment extends BaseFragment {

    private static final String TAG = "UI_ClienteDetalle";
    private static final String ARG_CLIENT_ID = "client_id";

    private ClienteDetalleViewModel viewModel;
    private BudgetAdapter adapter;
    private long clientDbId;
    private final NumberFormat currencyFormat = NumberFormat.getInstance(new Locale("es", "AR"));

    private RecyclerView rvBudgets;
    private ProgressBar pbLoading;
    private TextView tvInitials, tvName, tvEmail, tvPhone, tvBudgetsCount, tvTotalBilled, tvEmpty;

    public ClienteDetalleFragment() {}

    // Crea el fragment pasándole el id del cliente en un Bundle
    public static ClienteDetalleFragment newInstance(long clientDbId) {
        ClienteDetalleFragment f = new ClienteDetalleFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_CLIENT_ID, clientDbId);
        f.setArguments(args);
        return f;
    }

    // Ciclo de vida: infla el layout del fragment
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_cliente_detalle, container, false);
    }

    // Enlaza las vistas y configura la lista de presupuestos
    @Override
    protected void setupViews(View root) {
        Log.d(TAG, "setupViews");
        try {
            clientDbId = getArguments() != null ? getArguments().getLong(ARG_CLIENT_ID, 0) : 0;

            rvBudgets = root.findViewById(R.id.rvBudgetsCliente);
            pbLoading = root.findViewById(R.id.pbLoading);
            tvInitials = root.findViewById(R.id.tvInitials);
            tvName = root.findViewById(R.id.tvName);
            tvEmail = root.findViewById(R.id.tvEmail);
            tvPhone = root.findViewById(R.id.tvPhone);
            tvBudgetsCount = root.findViewById(R.id.tvBudgetsCount);
            tvTotalBilled = root.findViewById(R.id.tvTotalBilled);
            tvEmpty = root.findViewById(R.id.tvEmpty);

            rvBudgets.setLayoutManager(new LinearLayoutManager(getContext()));
            adapter = new BudgetAdapter(new ArrayList<>(), budget -> {
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).openBudgetDetail(budget.getDbId());
                }
            });
            rvBudgets.setAdapter(adapter);

            root.findViewById(R.id.btnVolver).setOnClickListener(v ->
                    requireActivity().getSupportFragmentManager().popBackStack());
        } catch (Exception e) {
            Log.e(TAG, "setupViews error", e);
        }
    }

    // Observa los LiveData del ViewModel y actualiza la pantalla
    @Override
    protected void observeViewModel() {
        viewModel = new ViewModelProvider(this).get(ClienteDetalleViewModel.class);

        viewModel.getClient().observe(getViewLifecycleOwner(), c -> {
            if (c == null) return;
            tvInitials.setText(c.getInitials());
            tvName.setText(c.getName());
            tvEmail.setText(c.getEmail());
            tvEmail.setVisibility(c.getEmail().isEmpty() ? View.GONE : View.VISIBLE);
            tvPhone.setText(c.getPhone());
            tvPhone.setVisibility(c.getPhone().isEmpty() ? View.GONE : View.VISIBLE);
            tvBudgetsCount.setText(String.valueOf(c.getBudgetsCount()));
            tvTotalBilled.setText(String.format("$%s", currencyFormat.format(c.getTotalBilled())));
        });

        viewModel.getBudgets().observe(getViewLifecycleOwner(), data -> {
            if (adapter != null && data != null) adapter.updateData(data);
        });

        viewModel.getStatus().observe(getViewLifecycleOwner(), state ->
                renderStatus(state, pbLoading, rvBudgets, tvEmpty,
                        "Este cliente todavía no tiene presupuestos."));

        viewModel.getErrorMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null && !msg.isEmpty()) showError(msg);
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        // Se recarga al volver del detalle/edición de un presupuesto
        if (viewModel != null) viewModel.load(clientDbId);
    }

    // Ciclo de vida: se sueltan las vistas para no perder memoria
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        rvBudgets = null;
        adapter = null;
        pbLoading = null;
        tvInitials = null;
        tvName = null;
        tvEmail = null;
        tvPhone = null;
        tvBudgetsCount = null;
        tvTotalBilled = null;
        tvEmpty = null;
    }
}
