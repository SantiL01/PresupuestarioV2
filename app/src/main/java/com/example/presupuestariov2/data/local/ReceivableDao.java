package com.example.presupuestariov2.data.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

// DAO de Room para cobros (capa Modelo)
@Dao
public interface ReceivableDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    long insert(ReceivableEntity receivable);

    @Update
    void update(ReceivableEntity receivable);

    @Query("UPDATE receivables SET status = :status WHERE id = :receivableDbId")
    void updateStatus(long receivableDbId, String status);

    @Query("SELECT * FROM receivables ORDER BY id DESC")
    List<ReceivableEntity> getAll();

    // Cobro asociado a un presupuesto
    @Query("SELECT * FROM receivables WHERE budgetId = :budgetDbId LIMIT 1")
    ReceivableEntity getByBudgetId(long budgetDbId);

    // Actualiza cliente y monto del cobro cuando se edita su presupuesto
    @Query("UPDATE receivables SET amount = :amount, clientId = :clientId WHERE budgetId = :budgetDbId")
    void updateForBudget(long budgetDbId, long clientId, double amount);

    @Query("SELECT COUNT(*) FROM receivables")
    int count();
}
