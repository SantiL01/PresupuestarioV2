package com.example.presupuestariov2.data.local;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

// Base de datos Room de la app (capa Modelo): junta todas las tablas y sus DAO
@Database(entities = {ClientEntity.class, BudgetEntity.class,
        BudgetItemEntity.class, ReceivableEntity.class, UserEntity.class},
        version = 2, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {
    private static volatile AppDatabase instance;

    public abstract ClientDao clientDao();
    public abstract BudgetDao budgetDao();
    public abstract ReceivableDao receivableDao();
    public abstract UserDao userDao();

    // Singleton: la base se crea una sola vez (synchronized para que dos hilos no la creen doble)
    public static AppDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    AppDatabase.class, "presupuestario.db")
                            .fallbackToDestructiveMigration()
                            .build();
                }
            }
        }
        return instance;
    }
}
