package com.example.presupuestariov2.ui.controladores;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.presupuestariov2.R;
import com.example.presupuestariov2.data.modelos.Budget;
import com.example.presupuestariov2.data.modelos.BudgetItem;
import com.example.presupuestariov2.data.modelos.Client;
import com.example.presupuestariov2.ui.adaptadores.NuevoItemAdapter;
import com.example.presupuestariov2.ui.viewmodels.NuevoPresupuestoViewModel;
import com.example.presupuestariov2.ui.viewmodels.state.UiStatus;
import com.example.presupuestariov2.utils.PdfExporter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// Pantalla para crear o editar un presupuesto (capa Vista)
public class NuevoPresupuestoFragment extends Fragment {

    private static final String TAG = "UI_NuevoPresupuesto";
    private static final String ARG_EDIT_BUDGET_ID = "edit_budget_id";

    private NuevoPresupuestoViewModel viewModel;
    private Spinner spinnerClienteNuevo;
    private EditText etDescripcionServicio;
    private RecyclerView rvItemsPresupuesto;
    private TextView tvSubtotal, tvTotal, tvTituloFormulario;
    private Button btnAgregarItem, btnGuardarPresupuesto, btnExportarPdf, btnNuevoCliente;
    private ImageView btnVolver;
    private ProgressBar pbSaving;

    private NuevoItemAdapter adapter;
    private final List<String> nombresClientes = new ArrayList<>();
    private final List<Client> clientesCache = new ArrayList<>();

    // Reutiliza este mismo formulario para editar un presupuesto existente
    public static NuevoPresupuestoFragment newInstanceForEdit(long budgetDbId) {
        NuevoPresupuestoFragment f = new NuevoPresupuestoFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_EDIT_BUDGET_ID, budgetDbId);
        f.setArguments(args);
        return f;
    }

    // Ciclo de vida: infla el layout del fragment
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_nuevo_presupuesto, container, false);
    }

    // Ciclo de vida: con la vista creada se configuran la lista, los botones y el ViewModel
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Log.d(TAG, "onViewCreated");
        try {
            viewModel = new ViewModelProvider(this).get(NuevoPresupuestoViewModel.class);

            spinnerClienteNuevo = view.findViewById(R.id.spinnerClienteNuevo);
            etDescripcionServicio = view.findViewById(R.id.etDescripcionServicio);
            rvItemsPresupuesto = view.findViewById(R.id.rvItemsPresupuesto);
            tvSubtotal = view.findViewById(R.id.tvSubtotal);
            tvTotal = view.findViewById(R.id.tvTotal);
            btnAgregarItem = view.findViewById(R.id.btnAgregarItem);
            btnGuardarPresupuesto = view.findViewById(R.id.btnGuardarPresupuesto);
            btnExportarPdf = view.findViewById(R.id.btnExportarPdf);
            btnNuevoCliente = view.findViewById(R.id.btnNuevoCliente);
            btnVolver = view.findViewById(R.id.btnVolver);
            tvTituloFormulario = view.findViewById(R.id.tvTituloFormulario);

            pbSaving = new ProgressBar(requireContext());
            pbSaving.setVisibility(View.GONE);

            // Cada alta/baja en la lista se sincroniza con el ViewModel
            adapter = new NuevoItemAdapter(() -> {
                viewModel.setItems(adapter.getItems());
                refreshTotals();
            });
            rvItemsPresupuesto.setLayoutManager(new LinearLayoutManager(getContext()));
            rvItemsPresupuesto.setAdapter(adapter);

            long editId = getArguments() != null ? getArguments().getLong(ARG_EDIT_BUDGET_ID, 0) : 0;
            if (editId > 0) {
                tvTituloFormulario.setText("Editar Presupuesto");
                btnGuardarPresupuesto.setText("Guardar cambios");
                viewModel.loadForEdit(editId);
            }

            observeViewModel();
            configurarBotones();
            viewModel.loadClients();
        } catch (Exception e) {
            Log.e(TAG, "onViewCreated error", e);
        }
    }

    // Observa los LiveData: clientes, ítems, total, guardado y PDF
    private void observeViewModel() {
        viewModel.getClients().observe(getViewLifecycleOwner(), data -> {
            try {
                clientesCache.clear();
                nombresClientes.clear();
                if (data != null) {
                    clientesCache.addAll(data);
                    for (Client c : data) nombresClientes.add(c.getName());
                }
                if (nombresClientes.isEmpty()) {
                    nombresClientes.add("Sin clientes - Crear uno nuevo");
                }
                ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(requireContext(),
                        android.R.layout.simple_spinner_item, new ArrayList<>(nombresClientes));
                spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                spinnerClienteNuevo.setAdapter(spinnerAdapter);
                prefillIfEditing();
            } catch (Exception e) {
                Log.e(TAG, "clientes observe", e);
            }
        });

        viewModel.getEditingBudget().observe(getViewLifecycleOwner(), b -> prefillIfEditing());

        viewModel.getItems().observe(getViewLifecycleOwner(), items -> {
            try {
                if (items == null) return;
                // Solo se reconstruye cuando la lista viene del ViewModel (carga para editar o vista recreada)
                if (adapter.getItems().size() != items.size()) {
                    adapter.setItems(items);
                    refreshTotals();
                }
            } catch (Exception e) {
                Log.e(TAG, "items observe", e);
            }
        });

        viewModel.getStatus().observe(getViewLifecycleOwner(), state ->
                btnGuardarPresupuesto.setEnabled(state != UiStatus.LOADING));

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

        viewModel.getTotalText().observe(getViewLifecycleOwner(), text -> {
            if (text != null) {
                tvSubtotal.setText(text);
                tvTotal.setText(text);
            }
        });

        viewModel.getSaved().observe(getViewLifecycleOwner(), saved -> {
            if (saved != null && saved) {
                try {
                    Toast.makeText(getContext(), viewModel.isEditing()
                            ? "Presupuesto actualizado"
                            : "Presupuesto guardado + cobro generado", Toast.LENGTH_SHORT).show();
                    viewModel.consumeSaved();
                    if (viewModel.isEditing()) {
                        // Vuelve a donde se abrió la edición (lista o detalle), que se recarga sola
                        requireActivity().getSupportFragmentManager().popBackStack();
                    } else if (getActivity() instanceof MainActivity) {
                        ((MainActivity) getActivity()).openPresupuestos();
                    } else {
                        requireActivity().getSupportFragmentManager().popBackStack();
                    }
                } catch (Exception e) {
                    Log.e(TAG, "saved observe", e);
                }
            }
        });

        viewModel.getErrorMessage().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null && !msg.isEmpty()) {
                try {
                    Toast.makeText(getContext(), msg, Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    Log.e(TAG, "error observe", e);
                }
            }
        });
    }

    // Vuelve a cargar los clientes del Spinner (ej: después de crear uno)
    public void recargarClientes() {
        if (viewModel != null) viewModel.loadClients();
    }

    // En modo edición, selecciona el cliente y completa la descripción originales (una sola vez)
    private void prefillIfEditing() {
        Budget b = viewModel.getEditingBudget().getValue();
        if (b == null || viewModel.isFormPrefilled() || clientesCache.isEmpty()) return;
        int pos = nombresClientes.indexOf(b.getClientName());
        if (pos >= 0) spinnerClienteNuevo.setSelection(pos);
        etDescripcionServicio.setText(b.getDescripcionServicio());
        viewModel.markFormPrefilled();
    }

    // Nombre del cliente elegido en el Spinner
    private String clienteSeleccionado() {
        return spinnerClienteNuevo.getSelectedItem() != null && !clientesCache.isEmpty()
                ? spinnerClienteNuevo.getSelectedItem().toString() : "";
    }

    // Asigna los clicks: volver, nuevo cliente, PDF, agregar ítem y guardar
    private void configurarBotones() {
        btnVolver.setOnClickListener(v -> {
            try {
                requireActivity().getSupportFragmentManager().popBackStack();
            } catch (Exception e) {
                Log.e(TAG, "volver", e);
            }
        });

        btnNuevoCliente.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).mostrarFormularioClientePublic();
            }
        });

        btnExportarPdf.setOnClickListener(v -> {
            try {
                viewModel.exportPdf(requireContext().getApplicationContext(), clienteSeleccionado(),
                        etDescripcionServicio.getText().toString());
            } catch (Exception e) {
                Log.e(TAG, "pdf", e);
            }
        });

        btnAgregarItem.setOnClickListener(v -> mostrarDialogoAgregarItem());
        btnGuardarPresupuesto.setOnClickListener(v -> guardarPresupuesto());
    }

    // Diálogo para cargar un ítem nuevo
    private void mostrarDialogoAgregarItem() {
        try {
            AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
            View dialogView = getLayoutInflater().inflate(R.layout.dialog_agregar_item, null);
            builder.setView(dialogView);

            EditText etDescItem = dialogView.findViewById(R.id.etDescItem);
            EditText etCantidadItem = dialogView.findViewById(R.id.etCantidadItem);
            Spinner spinnerUnidadItem = dialogView.findViewById(R.id.spinnerUnidadItem);
            EditText etPrecioItem = dialogView.findViewById(R.id.etPrecioItem);
            TextView tvDialogSubtotalLive = dialogView.findViewById(R.id.tvDialogSubtotalLive);

            String[] unidades = {"unid", "hs", "m", "cm", "m2", "ml", "kg", "g", "l", "caja", "global", "servicio"};
            ArrayAdapter<String> unAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, unidades);
            unAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            spinnerUnidadItem.setAdapter(unAdapter);

            TextWatcher tw = new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override
                public void afterTextChanged(Editable s) {
                    try {
                        double cant = Double.parseDouble(etCantidadItem.getText().toString());
                        double prec = Double.parseDouble(etPrecioItem.getText().toString());
                        tvDialogSubtotalLive.setText(String.format(Locale.getDefault(), "$ %.2f", cant * prec));
                    } catch (NumberFormatException e) {
                        tvDialogSubtotalLive.setText("$ 0.00");
                    } catch (Exception e) {
                        Log.e(TAG, "subtotal vivo", e);
                    }
                }
            };
            etCantidadItem.addTextChangedListener(tw);
            etPrecioItem.addTextChangedListener(tw);

            builder.setPositiveButton("Agregar", null);
            builder.setNegativeButton("Cancelar", (dialog, which) -> dialog.dismiss());

            AlertDialog dialog = builder.create();
            dialog.show();

            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                try {
                    String desc = etDescItem.getText().toString().trim();
                    String cantStr = etCantidadItem.getText().toString().trim();
                    String precStr = etPrecioItem.getText().toString().trim();

                    if (desc.isEmpty() || cantStr.isEmpty() || precStr.isEmpty()) {
                        Toast.makeText(getContext(), "Complete los campos obligatorios", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    final double cantidad;
                    final double precio;
                    try {
                        cantidad = Double.parseDouble(cantStr);
                        precio = Double.parseDouble(precStr);
                    } catch (NumberFormatException e) {
                        Toast.makeText(getContext(), "Cantidad o precio inválido", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String unidad = spinnerUnidadItem.getSelectedItem().toString();

                    // addItem notifica al listener, que sincroniza el ViewModel
                    adapter.addItem(new BudgetItem(desc, cantidad, unidad, precio));
                    dialog.dismiss();
                } catch (Exception e) {
                    Log.e(TAG, "agregar item", e);
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "dialogo item", e);
        }
    }

    // Crear o actualizar pasa por el ViewModel; el resultado llega por getSaved()/getErrorMessage()
    private void guardarPresupuesto() {
        try {
            viewModel.save(clienteSeleccionado(), etDescripcionServicio.getText().toString().trim());
        } catch (Exception e) {
            Log.e(TAG, "guardar", e);
        }
    }

    // Actualiza el total que se muestra en pantalla
    private void refreshTotals() {
        try {
            double total = adapter.calcularTotal();
            String text = String.format(Locale.getDefault(), "$ %.2f", total);
            tvSubtotal.setText(text);
            tvTotal.setText(text);
        } catch (Exception e) {
            Log.e(TAG, "totales", e);
        }
    }
}
