package com.example.presupuestariov2.ui.viewmodels;

import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.presupuestariov2.data.modelos.Budget;
import com.example.presupuestariov2.data.modelos.Client;
import com.example.presupuestariov2.data.repository.DataManager;
import com.example.presupuestariov2.ui.viewmodels.base.BaseViewModel;
import com.example.presupuestariov2.ui.viewmodels.state.UiStatus;

import java.util.ArrayList;
import java.util.List;

// ViewModel de la ficha de cliente (capa ViewModel). Sobrevive a la rotación
public class ClienteDetalleViewModel extends BaseViewModel {

    private static final String TAG = "VM_ClienteDetalle";

    private final MutableLiveData<Client> client = new MutableLiveData<>();
    private final MutableLiveData<List<Budget>> budgets = new MutableLiveData<>(new ArrayList<>());

    public LiveData<Client> getClient() {
        return client;
    }

    public LiveData<List<Budget>> getBudgets() {
        return budgets;
    }

    @Override
    protected String getTag() {
        return TAG;
    }

    // Carga cliente y presupuestos en un hilo secundario y los publica con postValue
    public void load(long clientDbId) {
        status.setValue(UiStatus.LOADING);
        Log.d(TAG, "load: inicio id=" + clientDbId);
        runInBackground(() -> {
            Client c = DataManager.getInstance().getClient(clientDbId);
            if (c == null) {
                errorMessage.postValue("El cliente ya no existe.");
                status.postValue(UiStatus.ERROR);
                return;
            }
            List<Budget> data = DataManager.getInstance().getBudgetsForClient(clientDbId);
            client.postValue(c);
            budgets.postValue(data);
            status.postValue(data.isEmpty() ? UiStatus.EMPTY : UiStatus.SUCCESS);
            Log.i(TAG, "load: ok presupuestos=" + data.size());
        });
    }
}
