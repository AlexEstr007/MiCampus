package com.example.micampus;

import android.content.Context;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

// Copia UNA VEZ lo que hay en la base SQLite de ESTE telefono hacia Firestore.
// - No sube contrasenas (las cuentas viven en Firebase Authentication).
// - Se puede ejecutar varias veces sin duplicar: usa ids fijos ("sqlite_<id>") y merge.
public class Migrador {

    public static void ejecutar(Context ctx, FirestoreRepo.Callback<String> cb) {
        DBHelper db = new DBHelper(ctx);
        ArrayList<String[]> usuarios = db.obtenerUsuarios();   // {nombre, correo, rol, total}
        ArrayList<Reporte> reportes = db.obtenerReportes(null);
        FirebaseFirestore fs = FirebaseFirestore.getInstance();

        List<DocumentReference> refs = new ArrayList<>();
        List<Map<String, Object>> datos = new ArrayList<>();

        for (String[] u : usuarios) {
            String correo = u[1].trim().toLowerCase(Locale.ROOT);
            Map<String, Object> m = new HashMap<>();
            m.put("nombre", u[0]);
            m.put("correo", correo);
            m.put("rol", u[2]);
            m.put("activo", true);
            m.put("fechaRegistro", FirestoreRepo.fechaHoy());
            refs.add(fs.collection("usuarios").document(correo));
            datos.add(m);
        }

        for (Reporte r : reportes) {
            Map<String, Object> m = new HashMap<>();
            m.put("correo", r.correo.trim().toLowerCase(Locale.ROOT));
            m.put("categoria", r.categoria);
            m.put("descripcion", r.descripcion);
            m.put("estado", r.estado);
            m.put("calificacion", r.calificacion);
            m.put("fecha", r.fecha);
            m.put("creadoMs", aMilisegundos(r.fecha));
            refs.add(fs.collection("reportes").document("sqlite_" + r.id));
            datos.add(m);
        }

        if (refs.isEmpty()) {
            cb.ok("No hay datos locales que migrar");
            return;
        }

        // Firestore permite maximo 500 operaciones por lote
        int lotes = (refs.size() + 399) / 400;
        AtomicInteger pendientes = new AtomicInteger(lotes);
        AtomicBoolean fallo = new AtomicBoolean(false);
        final String resumen = "Migrados " + usuarios.size() + " usuarios y " + reportes.size() + " reportes";

        for (int i = 0; i < refs.size(); i += 400) {
            WriteBatch lote = fs.batch();
            for (int j = i; j < Math.min(i + 400, refs.size()); j++) {
                lote.set(refs.get(j), datos.get(j), SetOptions.merge());
            }
            lote.commit()
                    .addOnSuccessListener(x -> {
                        if (pendientes.decrementAndGet() == 0 && !fallo.get()) {
                            cb.ok(resumen);
                        }
                    })
                    .addOnFailureListener(e -> {
                        if (fallo.compareAndSet(false, true)) {
                            cb.error(e.getMessage());
                        }
                    });
        }
    }

    // "dd/MM/yyyy" -> milisegundos (para poder ordenar los reportes)
    private static long aMilisegundos(String fecha) {
        try {
            Date d = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).parse(fecha);
            return d == null ? System.currentTimeMillis() : d.getTime();
        } catch (Exception e) {
            return System.currentTimeMillis();
        }
    }
}
