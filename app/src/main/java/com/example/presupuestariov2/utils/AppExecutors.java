package com.example.presupuestariov2.utils;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

// Maneja los hilos de la app (singleton): uno de fondo para la base y el hilo principal
public class AppExecutors {

    private static volatile AppExecutors instance;

    private final Executor diskIO;
    private final Executor mainThread;

    private AppExecutors() {
        diskIO = Executors.newFixedThreadPool(4);
        mainThread = new MainThreadExecutor();
    }

    // Singleton: siempre se usa la misma instancia
    public static AppExecutors getInstance() {
        if (instance == null) {
            synchronized (AppExecutors.class) {
                if (instance == null) {
                    instance = new AppExecutors();
                }
            }
        }
        return instance;
    }

    // Pool de 4 hilos secundarios para las tareas de base de datos
    public Executor diskIO() {
        return diskIO;
    }

    // Ejecutor del hilo principal (UI)
    public Executor mainThread() {
        return mainThread;
    }

    // Usa un Handler con el Looper principal para volver al hilo de UI
    private static class MainThreadExecutor implements Executor {
        private final Handler handler = new Handler(Looper.getMainLooper());

        @Override
        public void execute(Runnable command) {
            handler.post(command);
        }
    }
}
