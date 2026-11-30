package com.example.micampus;

import android.util.Log;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.SetOptions;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

// Capa de datos en la nube: reemplaza a DBHelper (SQLite).
// Colecciones de Firestore:  usuarios (id = correo en minusculas), reportes, bitacora
// OJO: Firestore trabaja de forma asincrona: las respuestas llegan por Callback.
public class FirestoreRepo {

    public interface Callback<T> {
        void ok(T dato);
        default void error(String mensaje) {
            Log.e("FirestoreRepo", mensaje == null ? "error" : mensaje);
        }
    }

    private static FirebaseFirestore fs() {
        return FirebaseFirestore.getInstance();
    }

    private static String id(String correo) {
        return correo.trim().toLowerCase(Locale.ROOT);
    }

    public static String fechaHoy() {
        return new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(new Date());
    }

    // ---------------- USUARIOS ----------------

    public static void guardarUsuario(String nombre, String correo, String rol, Callback<Boolean> cb) {
        Map<String, Object> u = new HashMap<>();
        u.put("nombre", nombre);
        u.put("correo", id(correo));
        u.put("rol", rol);
        u.put("activo", true);
        u.put("fechaRegistro", fechaHoy());
        fs().collection("usuarios").document(id(correo)).set(u, SetOptions.merge())
                .addOnSuccessListener(x -> { if (cb != null) cb.ok(true); })
                .addOnFailureListener(e -> { if (cb != null) cb.error(e.getMessage()); });
    }

    // Entrega null si el usuario no existe en Firestore
    public static void obtenerUsuario(String correo, Callback<Usuario> cb) {
        fs().collection("usuarios").document(id(correo)).get()
                .addOnSuccessListener(d -> cb.ok(d.exists() ? aUsuario(d) : null))
                .addOnFailureListener(e -> cb.error(e.getMessage()));
    }

    public static void actualizarNombre(String correo, String nombre) {
        fs().collection("usuarios").document(id(correo)).update("nombre", nombre);
    }

    public static void cambiarRol(String correo, String rol) {
        fs().collection("usuarios").document(id(correo)).update("rol", rol);
    }

    public static void cambiarActivo(String correo, boolean activo) {
        fs().collection("usuarios").document(id(correo)).update("activo", activo);
    }

    // Lista de usuarios en tiempo real (la usa el administrador)
    public static ListenerRegistration escucharUsuarios(Callback<ArrayList<Usuario>> cb) {
        return fs().collection("usuarios").addSnapshotListener((snap, e) -> {
            if (e != null || snap == null) {
                cb.error(e == null ? "sin datos" : e.getMessage());
                return;
            }
            ArrayList<Usuario> lista = new ArrayList<>();
            for (DocumentSnapshot d : snap.getDocuments()) {
                lista.add(aUsuario(d));
            }
            Collections.sort(lista, (a, b) -> {
                int c = a.rol.compareTo(b.rol);
                return c != 0 ? c : a.nombre.compareToIgnoreCase(b.nombre);
            });
            cb.ok(lista);
        });
    }

    private static Usuario aUsuario(DocumentSnapshot d) {
        Usuario u = new Usuario();
        u.nombre = d.getString("nombre") == null ? "" : d.getString("nombre");
        u.correo = d.getString("correo") == null ? d.getId() : d.getString("correo");
        u.rol = d.getString("rol") == null ? "alumno" : d.getString("rol");
        u.activo = !Boolean.FALSE.equals(d.getBoolean("activo"));
        return u;
    }

    // ---------------- REPORTES ----------------

    public static void agregarReporte(String correo, String categoria, String descripcion,
                                      Callback<Boolean> cb) {
        Map<String, Object> r = new HashMap<>();
        r.put("correo", id(correo));
        r.put("categoria", categoria);
        r.put("descripcion", descripcion);
        r.put("estado", "Pendiente");
        r.put("calificacion", 0);
        r.put("fecha", fechaHoy());
        r.put("creadoMs", System.currentTimeMillis());
        fs().collection("reportes").add(r)
                .addOnSuccessListener(x -> { if (cb != null) cb.ok(true); })
                .addOnFailureListener(e -> { if (cb != null) cb.error(e.getMessage()); });
    }

    // Si correo es null entrega TODOS los reportes (administrador).
    // Se vuelve a llamar solo cada vez que algo cambia (tiempo real).
    public static ListenerRegistration escucharReportes(String correo, Callback<ArrayList<Reporte>> cb) {
        Query q = fs().collection("reportes");
        if (correo != null) {
            q = q.whereEqualTo("correo", id(correo));
        }
        return q.addSnapshotListener((snap, e) -> {
            if (e != null || snap == null) {
                cb.error(e == null ? "sin datos" : e.getMessage());
                return;
            }
            ArrayList<Reporte> lista = new ArrayList<>();
            for (DocumentSnapshot d : snap.getDocuments()) {
                lista.add(aReporte(d));
            }
            // mas recientes primero (se ordena aqui para no necesitar indices en Firestore)
            Collections.sort(lista, (a, b) -> Long.compare(b.creadoMs, a.creadoMs));
            cb.ok(lista);
        });
    }

    // Entrega null si el reporte ya no existe
    public static void obtenerReporte(String idReporte, Callback<Reporte> cb) {
        fs().collection("reportes").document(idReporte).get()
                .addOnSuccessListener(d -> cb.ok(d.exists() ? aReporte(d) : null))
                .addOnFailureListener(e -> cb.error(e.getMessage()));
    }

    public static void actualizarReporte(String idReporte, String estado, int calificacion) {
        Map<String, Object> cambios = new HashMap<>();
        cambios.put("estado", estado);
        cambios.put("calificacion", calificacion);
        fs().collection("reportes").document(idReporte).update(cambios);
    }

    public static void eliminarReporte(String idReporte) {
        fs().collection("reportes").document(idReporte).delete();
    }

    private static Reporte aReporte(DocumentSnapshot d) {
        Reporte r = new Reporte();
        r.id = d.getId();
        r.correo = d.getString("correo") == null ? "" : d.getString("correo");
        r.categoria = d.getString("categoria") == null ? "Otro" : d.getString("categoria");
        r.descripcion = d.getString("descripcion") == null ? "" : d.getString("descripcion");
        r.estado = d.getString("estado") == null ? "Pendiente" : d.getString("estado");
        Long cal = d.getLong("calificacion");
        r.calificacion = cal == null ? 0 : cal.intValue();
        r.fecha = d.getString("fecha") == null ? "" : d.getString("fecha");
        Long ms = d.getLong("creadoMs");
        r.creadoMs = ms == null ? 0 : ms;
        return r;
    }

    // ---------------- BITACORA ----------------

    public static void registrarBitacora(String accion, String usuario, String detalle) {
        Map<String, Object> b = new HashMap<>();
        b.put("accion", accion);
        b.put("usuario", usuario);
        b.put("detalle", detalle);
        b.put("fechaHora", new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(new Date()));
        b.put("creadoMs", System.currentTimeMillis());
        fs().collection("bitacora").add(b);
    }
}
