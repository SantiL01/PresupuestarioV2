package com.example.presupuestariov2.ui.viewmodels;

import android.content.Context;
import android.net.Uri;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.presupuestariov2.data.modelos.Budget;
import com.example.presupuestariov2.data.modelos.BudgetItem;
import com.example.presupuestariov2.data.modelos.Client;
import com.example.presupuestariov2.data.modelos.User;
import com.example.presupuestariov2.data.repository.DataManager;
import com.example.presupuestariov2.ui.viewmodels.base.BaseViewModel;
import com.example.presupuestariov2.ui.viewmodels.state.UiStatus;
import com.example.presupuestariov2.utils.FormatUtils;
import com.example.presupuestariov2.utils.PdfExporter;
import com.example.presupuestariov2.utils.PreferencesManager;

import java.util.ArrayList;
import java.util.List;

// ViewModel del formulario de presupuesto: ítems, total, guardar y PDF (capa ViewModel)
public class NuevoPresupuestoViewModel extends BaseViewModel {

    private static final String TAG = "VM_NuevoPresupuesto";

    private final MutableLiveData<List<Client>> clients = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<BudgetItem>> items = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<String> totalText = new MutableLiveData<>(FormatUtils.money(0));
    private final MutableLiveData<Boolean> saved = new MutableLiveData<>(false);

    // Modo edición: presupuesto original que se está modificando
    private final MutableLiveData<Budget> editingBudget = new MutableLiveData<>();
    private long editingId = 0;
    private boolean formPrefilled = false;

    private final MutableLiveData<Uri> pdfUri = new MutableLiveData<>();
    private final MutableLiveData<Boolean> exporting = new MutableLiveData<>(false);

    public LiveData<List<Client>> getClients() {
        return clients;
    }

    public LiveData<List<BudgetItem>> getItems() {
        return items;
    }

    public LiveData<String> getTotalText() {
        return totalText;
    }

    public LiveData<Boolean> getSaved() {
        return saved;
    }

    public LiveData<Budget> getEditingBudget() {
        return editingBudget;
    }

    public LiveData<Uri> getPdfUri() {
        return pdfUri;
    }

    public LiveData<Boolean> getExporting() {
        return exporting;
    }

    public boolean isEditing() {
        return editingId > 0;
    }

    // El formulario se completa una sola vez con los datos originales (no se pisa al recrear la vista)
    public boolean isFormPrefilled() {
        return formPrefilled;
    }

    public void markFormPrefilled() {
        formPrefilled = true;
    }

    @Override
    protected String getTag() {
        return TAG;
    }

    // Carga los clientes para el Spinner en un hilo secundario
    public void loadClients() {
        status.setValue(UiStatus.LOADING);
        Log.d(TAG, "loadClients: inicio");
        runInBackground(() -> {
            try {
                List<Client> data = DataManager.getInstance().getClients();
                clients.postValue(data);
                status.postValue(UiStatus.SUCCESS);
                Log.i(TAG, "loadClients: ok n=" + data.size());
            } catch (Exception e) {
                Log.e(TAG, "loadClients: error", e);
                status.postValue(UiStatus.ERROR);
                errorMessage.postValue("No se pudieron cargar los clientes.");
            }
        });
    }

    // Carga un presupuesto existente para editarlo
    public void loadForEdit(long budgetDbId) {
        if (budgetDbId <= 0 || editingId == budgetDbId) return;
        editingId = budgetDbId;
        Log.d(TAG, "loadForEdit: id=" + budgetDbId);
        runInBackground(() -> {
            Budget b = DataManager.getInstance().getBudget(budgetDbId);
            if (b == null) {
                errorMessage.postValue("El presupuesto ya no existe.");
                return;
            }
            List<BudgetItem> original = b.getItemsCopy();
            items.postValue(original);
            totalText.postValue(FormatUtils.money(b.getTotalAmount()));
            editingBudget.postValue(b);
            Log.i(TAG, "loadForEdit: ok " + b.getId());
        });
    }

    // Agrega un ítem a la lista y recalcula el total
    public void addItem(String descripcion, double cantidad, String unidad, double precio) {
        try {
            if (descripcion == null || descripcion.trim().isEmpty()) {
                errorMessage.postValue("Complete la descripción del ítem.");
                return;
            }
            List<BudgetItem> current = items.getValue() != null
                    ? new ArrayList<>(items.getValue()) : new ArrayList<>();
            current.add(new BudgetItem(descripcion.trim(), cantidad, unidad, precio));
            items.setValue(current);
            updateTotal(current);
        } catch (Exception e) {
            Log.e(TAG, "addItem: error", e);
            errorMessage.postValue("No se pudo agregar el ítem.");
        }
    }

    // Quita un ítem y recalcula el total
    public void removeItem(int position) {
        try {
            List<BudgetItem> current = items.getValue() != null
                    ? new ArrayList<>(items.getValue()) : new ArrayList<>();
            if (position >= 0 && position < current.size()) {
                current.remove(position);
                items.setValue(current);
                updateTotal(current);
            }
        } catch (Exception e) {
            Log.e(TAG, "removeItem: error", e);
        }
    }

    // Sincroniza la lista con la que muestra el adaptador (altas y bajas desde la vista)
    public void setItems(List<BudgetItem> list) {
        List<BudgetItem> current = list != null ? new ArrayList<>(list) : new ArrayList<>();
        items.setValue(current);
        updateTotal(current);
    }

    // Actualiza el texto del total (LiveData)
    private void updateTotal(List<BudgetItem> list) {
        totalText.setValue(FormatUtils.money(sum(list)));
    }

    // Suma los subtotales de los ítems
    private double sum(List<BudgetItem> list) {
        double total = 0;
        for (BudgetItem it : list) {
            try {
                total += it.getSubtotal();
            } catch (Exception e) {
                Log.e(TAG, "sum: item inválido", e);
            }
        }
        return total;
    }

    // Valida y guarda el presupuesto; si se está editando llama a update
    public void save(String clientName, String descripcionServicio) {
        List<BudgetItem> current = items.getValue() != null
                ? new ArrayList<>(items.getValue()) : new ArrayList<>();
        if (current.isEmpty()) {
            errorMessage.setValue("Debe agregar al menos un ítem.");
            return;
        }
        if (clientName == null || clientName.isEmpty()) {
            errorMessage.setValue("Seleccione un cliente.");
            return;
        }
        if (isEditing()) {
            update(clientName, descripcionServicio, current);
            return;
        }
        status.setValue(UiStatus.LOADING);
        Log.d(TAG, "save: inicio cliente=" + clientName);
        runInBackground(() -> {
            try {
                double total = sum(current);
                String code = "#00" + (int) (Math.random() * 900 + 100);
                Budget budget = new Budget(code, clientName, "Hoy", total,
                        Budget.Status.BORRADOR,
                        descripcionServicio != null ? descripcionServicio.trim() : "",
                        new ArrayList<>(current));
                long id = DataManager.getInstance().addBudget(budget);
                if (id == -1 && DataManager.getInstance().isInitialized()) {
                    errorMessage.postValue("No se pudo guardar (verifique cliente/código).");
                    status.postValue(UiStatus.ERROR);
                    Log.e(TAG, "save: rechazado por repositorio", null);
                    return;
                }
                saved.postValue(true);
                status.postValue(UiStatus.SUCCESS);
                Log.i(TAG, "save: ok id=" + id);
            } catch (Exception e) {
                Log.e(TAG, "save: error", e);
                status.postValue(UiStatus.ERROR);
                errorMessage.postValue("No se pudo guardar el presupuesto.");
            }
        });
    }

    // Actualiza un presupuesto que ya existe
    private void update(String clientName, String descripcionServicio, List<BudgetItem> current) {
        Budget original = editingBudget.getValue();
        if (original == null) {
            errorMessage.setValue("Esperá a que se cargue el presupuesto.");
            return;
        }
        status.setValue(UiStatus.LOADING);
        Log.d(TAG, "update: inicio " + original.getId());
        runInBackground(() -> {
            try {
                double total = sum(current);
                // Cobro pagado: se permite corregir datos pero no el monto
                if (DataManager.getInstance().isBudgetPaid(original.getDbId())
                        && Math.abs(total - original.getTotalAmount()) > 0.001) {
                    errorMessage.postValue("El cobro de este presupuesto ya está pagado: no se puede modificar el monto.");
                    status.postValue(UiStatus.ERROR);
                    return;
                }
                Budget updated = new Budget(original.getId(), clientName, original.getDate(), total,
                        original.getStatus(),
                        descripcionServicio != null ? descripcionServicio.trim() : "",
                        new ArrayList<>(current));
                updated.setDbId(original.getDbId());
                if (!DataManager.getInstance().updateBudget(updated)) {
                    errorMessage.postValue("No se pudo actualizar (verifique el cliente).");
                    status.postValue(UiStatus.ERROR);
                    return;
                }
                saved.postValue(true);
                status.postValue(UiStatus.SUCCESS);
                Log.i(TAG, "update: ok " + original.getId());
            } catch (Exception e) {
                Log.e(TAG, "update: error", e);
                status.postValue(UiStatus.ERROR);
                errorMessage.postValue("No se pudo actualizar el presupuesto.");
            }
        });
    }

    // Exporta lo que está cargado en el formulario (aunque todavía no se haya guardado)
    public void exportPdf(Context appContext, String clientName, String descripcionServicio) {
        List<BudgetItem> current = items.getValue() != null
                ? new ArrayList<>(items.getValue()) : new ArrayList<>();
        if (current.isEmpty()) {
            errorMessage.setValue("Agregá al menos un ítem para exportar.");
            return;
        }
        if (Boolean.TRUE.equals(exporting.getValue())) return;
        exporting.setValue(true);
        Budget original = editingBudget.getValue();
        runInBackground(() -> {
            try {
                Budget draft = new Budget(original != null ? original.getId() : null,
                        clientName, original != null ? original.getDate() : "Hoy", sum(current),
                        original != null ? original.getStatus() : Budget.Status.BORRADOR,
                        descripcionServicio != null ? descripcionServicio.trim() : "", current);
                Client client = DataManager.getInstance().getClientByName(clientName);
                User user = DataManager.getInstance()
                        .getUserById(PreferencesManager.getInstance().getSessionUserId());
                Uri uri = PdfExporter.export(appContext, draft, client, user != null ? user.getName() : null);
                pdfUri.postValue(uri);
                Log.i(TAG, "exportPdf: ok");
            } catch (Exception e) {
                Log.e(TAG, "exportPdf: error", e);
                errorMessage.postValue("No se pudo exportar el PDF.");
            } finally {
                exporting.postValue(false);
            }
        });
    }

    // Limpia el evento del PDF para que no se repita (ej: al rotar)
    public void consumePdfUri() {
        pdfUri.setValue(null);
    }

    // Limpia el evento de guardado para que no se repita
    public void consumeSaved() {
        saved.setValue(false);
    }
}
