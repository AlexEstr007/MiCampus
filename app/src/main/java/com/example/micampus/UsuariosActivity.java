package com.example.micampus;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.HashMap;

// Pantalla del administrador: usuarios en tiempo real (cambiar rol, restablecer contraseña, desactivar)
public class UsuariosActivity extends AppCompatActivity {

    ListView lv;
    ArrayList<Usuario> usuarios = new ArrayList<>();
    HashMap<String, Integer> conteo = new HashMap<>();
    ArrayList<String> textos = new ArrayList<>();
    ArrayAdapter<String> adaptador;
    ListenerRegistration escuchaUsuarios, escuchaReportes;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_usuarios);

        lv = findViewById(R.id.lvUsuarios);
        ((TextView) findViewById(R.id.barraTitulo)).setText("Usuarios");
        findViewById(R.id.barraIzq).setOnClickListener(v -> finish());

        adaptador = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, textos);
        lv.setAdapter(adaptador);
        lv.setOnItemClickListener((padre, vista, pos, id) -> opciones(usuarios.get(pos)));
    }

    @Override
    protected void onStart() {
        super.onStart();
        escuchaUsuarios = FirestoreRepo.escucharUsuarios(lista -> {
            usuarios = lista;
            refrescar();
        });
        // Se cuentan los reportes de cada usuario
        escuchaReportes = FirestoreRepo.escucharReportes(null, lista -> {
            conteo.clear();
            for (Reporte r : lista) {
                Integer n = conteo.get(r.correo);
                conteo.put(r.correo, n == null ? 1 : n + 1);
            }
            refrescar();
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (escuchaUsuarios != null) escuchaUsuarios.remove();
        if (escuchaReportes != null) escuchaReportes.remove();
    }

    void refrescar() {
        textos.clear();
        for (Usuario u : usuarios) {
            Integer n = conteo.get(u.correo);
            String rol = u.rol.equals("admin") ? "Administrador" : "Alumno";
            String extra = u.activo ? "" : "  ·  DESACTIVADA";
            textos.add(u.nombre + "\n" + u.correo + "\n" + rol + "  ·  "
                    + (n == null ? 0 : n) + " reportes" + extra);
        }
        adaptador.notifyDataSetChanged();
        ((TextView) findViewById(R.id.tvTotalUsuarios)).setText(
                "Usuarios registrados: " + usuarios.size());
    }

    void opciones(Usuario u) {
        final String miCorreo = Sesion.get(this, "correo");
        if (u.correo.equalsIgnoreCase(miCorreo)) {
            Toast.makeText(this, "No puedes modificar tu propia cuenta", Toast.LENGTH_SHORT).show();
            return;
        }
        final String nuevoRol = u.rol.equals("admin") ? "alumno" : "admin";
        String[] items = {
                u.rol.equals("admin") ? "Cambiar a Alumno" : "Cambiar a Administrador",
                "Enviar correo para restablecer contraseña",
                u.activo ? "Desactivar cuenta" : "Activar cuenta"};

        new AlertDialog.Builder(this)
                .setTitle(u.nombre)
                .setItems(items, (d, cual) -> {
                    if (cual == 0) {
                        FirestoreRepo.cambiarRol(u.correo, nuevoRol);
                        FirestoreRepo.registrarBitacora("Cambio de rol", miCorreo,
                                u.correo + " → " + nuevoRol);
                    } else if (cual == 1) {
                        FirebaseAuth.getInstance().sendPasswordResetEmail(u.correo)
                                .addOnCompleteListener(t -> Toast.makeText(this,
                                        t.isSuccessful() ? "Correo de restablecimiento enviado"
                                                : "No se pudo enviar el correo",
                                        Toast.LENGTH_LONG).show());
                        FirestoreRepo.registrarBitacora("Restablecer contraseña", miCorreo, u.correo);
                    } else {
                        FirestoreRepo.cambiarActivo(u.correo, !u.activo);
                        FirestoreRepo.registrarBitacora(u.activo ? "Cuenta desactivada" : "Cuenta activada",
                                miCorreo, u.correo);
                    }
                })
                .show();
    }
}
