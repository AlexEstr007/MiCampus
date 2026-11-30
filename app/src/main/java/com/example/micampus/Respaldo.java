package com.example.micampus;

import android.content.Context;
import android.widget.Toast;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Respaldo: exporta las colecciones de Firestore (usuarios, reportes y bitacora)
 * a un archivo JSON guardado en el dispositivo.
 */
public class Respaldo {

    private static final String[] COLECCIONES = {"usuarios", "reportes", "bitacora"};

    /** Inicia el respaldo completo. */
    public static void exportar(Context ctx) {
        leer(ctx, 0, new JSONObject());
    }

    /** Lee una colección tras otra y las junta en un solo JSON. */
    private static void leer(Context ctx, int i, JSONObject respaldo) {
        if (i == COLECCIONES.length) {
            guardar(ctx, respaldo);
            return;
        }
        FirebaseFirestore.getInstance().collection(COLECCIONES[i]).get()
                .addOnSuccessListener(snap -> {
                    try {
                        JSONArray arr = new JSONArray();
                        for (DocumentSnapshot d : snap.getDocuments()) {
                            JSONObject o = new JSONObject(d.getData());
                            o.put("_id", d.getId());
                            arr.put(o);
                        }
                        respaldo.put(COLECCIONES[i], arr);
                    } catch (Exception e) {
                        Toast.makeText(ctx, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                    leer(ctx, i + 1, respaldo);
                })
                .addOnFailureListener(e -> Toast.makeText(ctx,
                        "Error al respaldar: " + e.getMessage(), Toast.LENGTH_LONG).show());
    }

    /** Escribe el archivo respaldo_micampus_FECHA.json y lo registra en la bitácora. */
    private static void guardar(Context ctx, JSONObject respaldo) {
        try {
            String fecha = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(new Date());
            File f = new File(ctx.getExternalFilesDir(null), "respaldo_micampus_" + fecha + ".json");
            FileWriter w = new FileWriter(f);
            w.write(respaldo.toString(2));
            w.close();
            Toast.makeText(ctx, "Respaldo guardado: " + f.getName(), Toast.LENGTH_LONG).show();
            FirestoreRepo.registrarBitacora("Respaldo exportado", Sesion.get(ctx, "correo"), f.getName());
        } catch (Exception e) {
            Toast.makeText(ctx, "Error al guardar: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}