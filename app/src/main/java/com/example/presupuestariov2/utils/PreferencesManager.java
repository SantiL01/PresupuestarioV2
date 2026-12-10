package com.example.presupuestariov2.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.appcompat.app.AppCompatDelegate;

// Guarda configuraciones con SharedPreferences (singleton): tema, plazo de cobro y sesión
public class PreferencesManager {

    private static final String TAG = "Utils_Prefs";
    private static final String PREFS_NAME = "presupuestario_prefs";
    private static final String KEY_DUE_DAYS = "due_days";
    private static final String KEY_SESSION_USER_ID = "session_user_id";
    private static final String KEY_DARK_MODE = "dark_mode";

    public static final int DEFAULT_DUE_DAYS = 30;
    public static final int[] DUE_DAYS_OPTIONS = {15, 30, 60, 90};

    private static volatile PreferencesManager instance;

    private SharedPreferences prefs;

    private PreferencesManager() {}

    // Singleton: siempre se usa la misma instancia
    public static PreferencesManager getInstance() {
        if (instance == null) {
            synchronized (PreferencesManager.class) {
                if (instance == null) {
                    instance = new PreferencesManager();
                }
            }
        }
        return instance;
    }

    // Se inicializa con el Context de la aplicación
    public synchronized void init(Context context) {
        if (prefs != null) return;
        prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        applyNightMode();
        Log.d(TAG, "init ok");
    }

    // ===== Tema =====

    public boolean isDarkMode() {
        if (prefs == null) return false;
        return prefs.getBoolean(KEY_DARK_MODE, false);
    }

    public void setDarkMode(boolean enabled) {
        if (prefs == null) return;
        prefs.edit().putBoolean(KEY_DARK_MODE, enabled).apply();
        applyNightMode();
        Log.i(TAG, "setDarkMode " + enabled);
    }

    // El tema lo decide la app, no el teléfono: así los colores nunca se mezclan
    private void applyNightMode() {
        AppCompatDelegate.setDefaultNightMode(isDarkMode()
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO);
    }

    public int getDueDays() {
        if (prefs == null) return DEFAULT_DUE_DAYS;
        return prefs.getInt(KEY_DUE_DAYS, DEFAULT_DUE_DAYS);
    }

    public void setDueDays(int days) {
        if (prefs == null || days <= 0) return;
        prefs.edit().putInt(KEY_DUE_DAYS, days).apply();
        Log.i(TAG, "setDueDays " + days);
    }

    // ===== Sesión =====

    public long getSessionUserId() {
        if (prefs == null) return -1;
        return prefs.getLong(KEY_SESSION_USER_ID, -1);
    }

    public boolean hasSession() {
        return getSessionUserId() > 0;
    }

    // Guarda el id del usuario logueado (sesión iniciada)
    public void startSession(long userId) {
        if (prefs == null || userId <= 0) return;
        prefs.edit().putLong(KEY_SESSION_USER_ID, userId).apply();
        Log.i(TAG, "startSession " + userId);
    }

    // Borra la sesión (cerrar sesión)
    public void clearSession() {
        if (prefs == null) return;
        prefs.edit().remove(KEY_SESSION_USER_ID).apply();
        Log.i(TAG, "clearSession");
    }

    // Fecha de vencimiento a partir de ahora según el plazo configurado
    public long dueDateFromNow() {
        return System.currentTimeMillis() + getDueDays() * 24L * 60 * 60 * 1000;
    }
}
