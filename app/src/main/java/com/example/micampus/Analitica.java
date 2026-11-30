package com.example.micampus;

import android.content.Context;
import android.os.Bundle;
import com.google.firebase.analytics.FirebaseAnalytics;

/**
 * Registra eventos de uso de la app en Firebase Analytics.
 * Se usa para medir inicios de sesión, reportes creados, cambios de estado
 * y calificaciones.
 */
public class Analitica {

    /** Envía un evento con un parámetro a Firebase Analytics. */
    public static void evento(Context ctx, String nombre, String parametro, String valor) {
        Bundle b = new Bundle();
        b.putString(parametro, valor);
        FirebaseAnalytics.getInstance(ctx).logEvent(nombre, b);
    }
}