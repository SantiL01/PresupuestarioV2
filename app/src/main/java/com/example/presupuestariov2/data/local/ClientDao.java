package com.example.presupuestariov2.data.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

// DAO de Room para clientes (capa Modelo)
@Dao
public interface ClientDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    long insert(ClientEntity client);

    @Update
    void update(ClientEntity client);

    @Query("SELECT * FROM clients ORDER BY name COLLATE NOCASE ASC")
    List<ClientEntity> getAll();

    @Query("SELECT * FROM clients WHERE id = :id LIMIT 1")
    ClientEntity getById(long id);

    // Busca un cliente por su nombre
    @Query("SELECT * FROM clients WHERE name = :name LIMIT 1")
    ClientEntity getByName(String name);

    // Cantidad de clientes (si es 0 se cargan los datos de ejemplo)
    @Query("SELECT COUNT(*) FROM clients")
    int count();
}
