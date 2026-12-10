package com.example.presupuestariov2.ui.viewmodels;

import android.content.Context;
import android.net.Uri;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.presupuestariov2.data.modelos.Budget;
import com.example.presupuestariov2.data.modelos.Client;
import com.example.presupuestariov2.data.modelos.User;
import com.example.presupuestariov2.data.repository.DataManager;
import com.example.presupuestariov2.ui.viewmodels.base.BaseViewModel;
import com.example.presupuestariov2.ui.viewmodels.state.UiStatus;
import com.example.presupuestariov2.utils.PdfExporter;
import com.example.presupuestariov2.utils.PreferencesManager;

// ViewModel del detalle de presupuesto (capa ViewModel)
public class PresupuestoDetalleViewModel extends BaseViewModel {

    private static final String TAG = "VM_PresupuestoDetalle";

    private final MutableLiveData<Budget> budget = new MutableLiveData<>();
    private final MutableLiveData<Boolean> paid = new MutableLiveData<>(false);
    private final MutableLiveData<Uri> pdfUri = new MutableLiveData<>();
    private final MutableLiveData<Boolean> exporting = new MutableLiveData<>(false);

    public LiveData<Budget> getBudget() {
        return budget;
    }

    public LiveData<Boolean> getPaid() {
        return paid;
    }

    public LiveData<Uri> getPdfUri() {
        return pdfUri;
    }

    public LiveData<Boolean> getExporting() {
        return exporting;
    }

    @Override
    protected String getTag() {
        return TAG;
    }

    // Carga el presupuesto y si está pagado, en un hilo secundario
    public void load(long budgetDbId) {
        status.setValue(UiStatus.LOADING);
        Log.d(TAG, "load: inicio id=" + budgetDbId);
        runInBackground(() -> {
            Budget b = DataManager.getInstance().getBudget(budgetDbId);
            if (b == null) {
                errorMessage.postValue("El presupuesto ya no existe.");
                status.postValue(UiStatus.EMPTY);
                return;
            }
            paid.postValue(DataManager.getInstance().isBudgetPaid(budgetDbId));
            budget.postValue(b);
            status.postValue(UiStatus.SUCCESS);
            Log.i(TAG, "load: ok " + b.getId());
        });
    }

    // Se recibe el Context de la aplicación solo para escribir el archivo (no se guarda)
    public void exportPdf(Context appContext) {
        Budget b = budget.getValue();
        if (b == null || Boolean.TRUE.equals(exporting.getValue())) return;
        exporting.setValue(true);
        runInBackground(() -> {
            try {
                Client client = DataManager.getInstance().getClient(b.getClientId());
                User user = DataManager.getInstance()
                        .getUserById(PreferencesManager.getInstance().getSessionUserId());
                Uri uri = PdfExporter.export(appContext, b, client, user != null ? user.getName() : null);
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

    // Limpia el evento del PDF para que no se repita
    public void consumePdfUri() {
        pdfUri.setValue(null);
    }
}
