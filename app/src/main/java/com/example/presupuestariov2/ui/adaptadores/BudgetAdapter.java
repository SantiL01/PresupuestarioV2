package com.example.presupuestariov2.ui.adaptadores;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.presupuestariov2.R;
import com.example.presupuestariov2.data.modelos.Budget;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

// Adaptador del RecyclerView de presupuestos (capa Vista)
public class BudgetAdapter extends RecyclerView.Adapter<BudgetAdapter.BudgetViewHolder> {

    // Interfaz para avisarle al Fragment qué presupuesto se tocó
    public interface OnBudgetClickListener {
        void onBudgetClick(Budget budget);
    }

    private List<Budget> items;
    private final OnBudgetClickListener listener;
    private final NumberFormat currencyFormat = NumberFormat.getInstance(new Locale("es", "AR"));

    public BudgetAdapter(List<Budget> items, OnBudgetClickListener listener) {
        this.items = items;
        this.listener = listener;
    }

    // Reemplaza la lista y refresca el RecyclerView
    public void updateData(List<Budget> newItems) {
        this.items = newItems;
        notifyDataSetChanged();
    }

    // Infla el layout de cada fila
    @NonNull
    @Override
    public BudgetViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_budget, parent, false);
        return new BudgetViewHolder(view);
    }

    // Carga los datos del presupuesto en la fila
    @Override
    public void onBindViewHolder(@NonNull BudgetViewHolder holder, int position) {
        Budget budget = items.get(position);

        holder.tvBudgetTitle.setText(String.format("Presupuesto %s", budget.getId()));
        holder.tvClientName.setText(budget.getClientName());
        holder.tvDate.setText(budget.getDate());
        holder.tvAmount.setText(String.format("$%s", currencyFormat.format(budget.getTotalAmount())));

        holder.tvStatus.setText(statusText(budget.getStatus()));
        holder.tvStatus.setTextColor(ContextCompat.getColor(holder.itemView.getContext(),
                statusColor(budget.getStatus())));

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onBudgetClick(budget);
        });
    }

    // Compartidos con la vista de detalle para que los estados se vean igual en toda la app
    public static String statusText(Budget.Status status) {
        if (status == null) return "Borrador";
        switch (status) {
            case APROBADO: return "Aprobado";
            case RECHAZADO: return "Rechazado";
            case ENVIADO: return "Enviado";
            case BORRADOR:
            default: return "Borrador";
        }
    }

    // Color según el estado
    public static int statusColor(Budget.Status status) {
        if (status == null) return R.color.text_secondary;
        switch (status) {
            case APROBADO: return R.color.status_paid;     // Reutilizamos el verde
            case RECHAZADO: return R.color.status_overdue; // Reutilizamos el rojo
            case ENVIADO: return R.color.primary_blue;     // Azul para enviado
            case BORRADOR:
            default: return R.color.text_secondary;        // Gris para borrador
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    // ViewHolder: guarda las vistas de la fila para no buscarlas cada vez
    static class BudgetViewHolder extends RecyclerView.ViewHolder {
        TextView tvBudgetTitle;
        TextView tvClientName;
        TextView tvDate;
        TextView tvAmount;
        TextView tvStatus;

        BudgetViewHolder(@NonNull View itemView) {
            super(itemView);
            tvBudgetTitle = itemView.findViewById(R.id.tvBudgetTitle);
            tvClientName = itemView.findViewById(R.id.tvClientName);
            tvDate = itemView.findViewById(R.id.tvDate);
            tvAmount = itemView.findViewById(R.id.tvAmount);
            tvStatus = itemView.findViewById(R.id.tvStatus);
        }
    }
}