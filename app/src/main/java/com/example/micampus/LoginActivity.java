package com.example.micampus;

import android.content.Intent;
import android.os.Bundle;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

// Login con Firebase Authentication. El nombre y el rol se leen de Firestore.
// Usuarios antiguos (que solo existian en SQLite) se pasan a Firebase la primera vez que entran.
public class LoginActivity extends AppCompatActivity {

    EditText etCorreo, etPassword;
    boolean verPassword = false;
    FirebaseAuth auth;
    DBHelper db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        auth = FirebaseAuth.getInstance();
        db = new DBHelper(this);   // solo para migrar usuarios antiguos

        ((TextView) findViewById(R.id.barraTitulo)).setText("MiCampus");
        findViewById(R.id.barraIzq).setVisibility(View.INVISIBLE);

        etCorreo = findViewById(R.id.etCorreo);
        etPassword = findViewById(R.id.etPassword);

        findViewById(R.id.tvVer).setOnClickListener(v -> {
            verPassword = !verPassword;
            if (verPassword) {
                etPassword.setTransformationMethod(HideReturnsTransformationMethod.getInstance());
            } else {
                etPassword.setTransformationMethod(PasswordTransformationMethod.getInstance());
            }
            etPassword.setSelection(etPassword.getText().length());
        });

        findViewById(R.id.btnEntrar).setOnClickListener(v -> {
            String correo = etCorreo.getText().toString().trim().toLowerCase();
            String password = etPassword.getText().toString().trim();

            if (correo.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Llena todos los campos", Toast.LENGTH_SHORT).show();
                return;
            }

            v.setEnabled(false);
            auth.signInWithEmailAndPassword(correo, password).addOnCompleteListener(this, task -> {
                if (task.isSuccessful()) {
                    cargarPerfil(v, correo, password);
                    return;
                }
                // No entro: puede ser un usuario antiguo que solo estaba en SQLite
                String[] local = db.login(correo, password);
                if (local != null && password.length() >= 6) {
                    auth.createUserWithEmailAndPassword(correo, password)
                            .addOnCompleteListener(this, t2 -> {
                                if (t2.isSuccessful()) {
                                    cargarPerfil(v, correo, password);
                                } else {
                                    fallo(v, "No se pudo iniciar sesión");
                                }
                            });
                } else {
                    fallo(v, "Correo o contraseña incorrectos");
                }
            });
        });

        findViewById(R.id.tvOlvide).setOnClickListener(v -> {
            String correo = etCorreo.getText().toString().trim();
            if (correo.isEmpty()) {
                Toast.makeText(this, "Escribe tu correo y vuelve a tocar esta opción",
                        Toast.LENGTH_LONG).show();
                return;
            }
            auth.sendPasswordResetEmail(correo).addOnCompleteListener(t ->
                    Toast.makeText(this, t.isSuccessful()
                                    ? "Te enviamos un correo para restablecer tu contraseña"
                                    : "No se pudo enviar el correo",
                            Toast.LENGTH_LONG).show());
        });

        findViewById(R.id.tvRegistro).setOnClickListener(v ->
                startActivity(new Intent(this, RegistroActivity.class)));
    }

    // Ya inicio sesion en Firebase: ahora se lee su perfil (nombre y rol) de Firestore
    private void cargarPerfil(View boton, String correo, String password) {
        final String[] local = db.login(correo, password);   // null si no estaba en SQLite

        FirestoreRepo.obtenerUsuario(correo, new FirestoreRepo.Callback<Usuario>() {
            @Override
            public void ok(Usuario u) {
                if (u != null) {
                    if (!u.activo) {
                        auth.signOut();
                        fallo(boton, "Tu cuenta está desactivada. Contacta al administrador");
                        return;
                    }
                    abrir(correo, u.nombre, u.rol);
                } else if (local != null) {
                    // Usuario antiguo: se crea su perfil en Firestore con los datos de SQLite
                    FirestoreRepo.guardarUsuario(local[0], correo, local[1], null);
                    abrir(correo, local[0], local[1]);
                } else {
                    auth.signOut();
                    fallo(boton, "Tu cuenta no está registrada en el sistema");
                }
            }

            @Override
            public void error(String mensaje) {
                auth.signOut();
                fallo(boton, "No se pudo leer tu perfil: " + mensaje);
            }
        });
    }

    private void abrir(String correo, String nombre, String rol) {
        Sesion.guardar(this, correo, nombre, rol);
        FirestoreRepo.registrarBitacora("Inicio de sesión", correo, "Rol: " + rol);
        Analitica.evento(this, "inicio_sesion", "rol", rol);
        if (rol.equals("admin")) {
            startActivity(new Intent(this, AdminActivity.class));
        } else {
            startActivity(new Intent(this, MenuActivity.class));
        }
        finish();
    }

    private void fallo(View boton, String mensaje) {
        boton.setEnabled(true);
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show();
    }
}
