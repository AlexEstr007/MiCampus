package com.example.micampus;

import android.os.Bundle;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

// Registro de usuarios nuevos: cuenta en Firebase Authentication + perfil en Firestore
public class RegistroActivity extends AppCompatActivity {

    private FirebaseAuth auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_registro);

        auth = FirebaseAuth.getInstance();

        ((TextView) findViewById(R.id.barraTitulo)).setText("Crear cuenta");
        findViewById(R.id.barraIzq).setOnClickListener(v -> finish());

        EditText etNombre = findViewById(R.id.etNombre);
        EditText etCorreo = findViewById(R.id.etCorreo);
        EditText etPassword = findViewById(R.id.etPassword);

        findViewById(R.id.btnRegistrar).setOnClickListener(v -> {
            String nombre = etNombre.getText().toString().trim();
            String correo = etCorreo.getText().toString().trim().toLowerCase();
            String password = etPassword.getText().toString().trim();

            if (nombre.isEmpty() || correo.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Llena todos los campos", Toast.LENGTH_SHORT).show();
            } else if (!correo.contains("@")) {
                Toast.makeText(this, "Escribe un correo válido", Toast.LENGTH_SHORT).show();
            } else if (password.length() < 6) {
                Toast.makeText(this, "La contraseña debe tener al menos 6 caracteres",
                        Toast.LENGTH_SHORT).show();
            } else {
                v.setEnabled(false);
                auth.createUserWithEmailAndPassword(correo, password)
                        .addOnCompleteListener(this, task -> {
                            if (task.isSuccessful()) {
                                // Ya hay sesion: se guarda el perfil del alumno en Firestore
                                FirestoreRepo.guardarUsuario(nombre, correo, "alumno",
                                        new FirestoreRepo.Callback<Boolean>() {
                                            @Override
                                            public void ok(Boolean listo) {
                                                FirestoreRepo.registrarBitacora("Registro de usuario",
                                                        correo, "Cuenta creada");
                                                Analitica.evento(RegistroActivity.this, "registro_usuario", "rol", "alumno");
                                                Toast.makeText(RegistroActivity.this,
                                                        "Cuenta creada, ya puedes iniciar sesión",
                                                        Toast.LENGTH_SHORT).show();
                                                finish();
                                            }

                                            @Override
                                            public void error(String mensaje) {
                                                v.setEnabled(true);
                                                Toast.makeText(RegistroActivity.this,
                                                        "No se pudo guardar tu perfil: " + mensaje,
                                                        Toast.LENGTH_LONG).show();
                                            }
                                        });
                            } else {
                                v.setEnabled(true);
                                String msg = task.getException() != null
                                        ? task.getException().getMessage()
                                        : "Error desconocido";
                                Toast.makeText(this, "Error: " + msg, Toast.LENGTH_LONG).show();
                            }
                        });
            }
        });
    }
}
