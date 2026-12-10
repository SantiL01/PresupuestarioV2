package com.example.presupuestariov2.data.local;
//room
import androidx.room.Dao;
import androidx.room.Embedded;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Relation;
import androidx.room.Transaction;
import androidx.room.Update;

import java.util.List;

// DAO de Room para presupuestos (capa Modelo): acá están las consultas SQL
@Dao
public interface BudgetDao {

    // Presupuesto junto con sus ítems (relación 1 a muchos con @Relation)
    class BudgetWithItems {
        @Embedded
        public BudgetEntity budget;

        @Relation(parentColumn = "id", entityColumn = "budgetId")
        public List<BudgetItemEntity> items;
    }

    // Inserta un presupuesto y devuelve el id que generó Room
    @Insert(onConflict = OnConflictStrategy.ABORT)
    long insertBudget(BudgetEntity budget);

    // Guarda los ítems de un presupuesto
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertItems(List<BudgetItemEntity> items);

    @Update
    void updateBudget(BudgetEntity budget);

    // Cambia solo el estado del presupuesto
    @Query("UPDATE budgets SET status = :status WHERE id = :budgetDbId")
    void updateStatus(long budgetDbId, String status);

    @Query("SELECT * FROM budgets ORDER BY id DESC")
    List<BudgetEntity> getAllBudgets();

    @Query("SELECT * FROM budgets WHERE code = :code LIMIT 1")
    BudgetEntity getByCode(String code);

    // Trae todos los presupuestos con sus ítems (@Transaction para que la lectura sea consistente)
    @Transaction
    @Query("SELECT * FROM budgets ORDER BY id DESC")
    List<BudgetWithItems> getBudgetsWithItems();

    @Query("SELECT * FROM budget_items WHERE budgetId = :budgetDbId")
    List<BudgetItemEntity> getItemsForBudget(long budgetDbId);

    @Transaction
    @Query("SELECT * FROM budgets WHERE id = :budgetDbId LIMIT 1")
    BudgetWithItems getBudgetWithItems(long budgetDbId);

    @Query("SELECT * FROM budgets WHERE id = :budgetDbId LIMIT 1")
    BudgetEntity getById(long budgetDbId);

    // Borra los ítems de un presupuesto (al editar se reemplazan por los nuevos)
    @Query("DELETE FROM budget_items WHERE budgetId = :budgetDbId")
    void deleteItemsForBudget(long budgetDbId);

    // Los ítems y el cobro asociado se borran en cascada (ForeignKey.CASCADE)
    @Query("DELETE FROM budgets WHERE id = :budgetDbId")
    int deleteBudget(long budgetDbId);

    @Query("SELECT COUNT(*) FROM budgets")
    int count();
}
