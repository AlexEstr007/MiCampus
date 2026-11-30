package com.example.micampus;

import android.content.Intent;
import android.os.Bundle;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.firestore.ListenerRegistration;

// Pantalla 7: Panel de administracion (estadisticas en tiempo real desde Firestore)
public class AdminActivity extends AppCompatActivity {

    ListenerRegistration escucha;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin);

        ((TextView) findViewById(R.id.barraTitulo)).setText("Administración");

        // Icono de menu (☰)
        TextView barraIzq = findViewById(R.id.barraIzq);
        barraIzq.setText("☰");
        barraIzq.setTextSize(24);
        barraIzq.setOnClickListener(v -> {
            PopupMenu menu = new PopupMenu(this, v);
            menu.getMenu().add(0, 1, 0, "Migrar datos locales (SQLite) a Firestore");
            menu.getMenu().add(0, 3, 1, "Exportar respaldo (JSON)");
            menu.getMenu().add(0, 2, 2, "Cerrar sesión");
            menu.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == 1) {
                    migrar();
                } else if (item.getItemId() == 3) {
                    Respaldo.exportar(this);
                } else {
                    Sesion.cerrar(this);
                }
                return true;
            });
            menu.show();
        });

        findViewById(R.id.rowReportes).setOnClickListener(v ->
                startActivity(new Intent(this, MisReportesActivity.class)));
        findViewById(R.id.rowUsuarios).setOnClickListener(v ->
                startActivity(new Intent(this, UsuariosActivity.class)));
        findViewById(R.id.rowConfig).setOnClickListener(v ->
                startActivity(new Intent(this, ConfiguracionActivity.class)));
    }

    private void migrar() {
        Toast.makeText(this, "Migrando datos...", Toast.LENGTH_SHORT).show();
        Migrador.ejecutar(this, new FirestoreRepo.Callback<String>() {
            @Override
            public void ok(String resumen) {
                Toast.makeText(AdminActivity.this, resumen, Toast.LENGTH_LONG).show();
                FirestoreRepo.registrarBitacora("Migración SQLite → Firestore",
                        Sesion.get(AdminActivity.this, "correo"), resumen);
            }

            @Override
            public void error(String mensaje) {
                Toast.makeText(AdminActivity.this, "Error al migrar: " + mensaje,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    // Las estadisticas se actualizan solas cada vez que cambia algo en Firestore
    @Override
    protected void onStart() {
        super.onStart();
        escucha = FirestoreRepo.escucharReportes(null, lista -> {
            int total = lista.size(), sol = 0, proc = 0, pend = 0;
            for (Reporte r : lista) {
                if (r.estado.equals("Solucionado")) sol++;
                else if (r.estado.equals("En proceso")) proc++;
                else pend++;
            }
            ((TextView) findViewById(R.id.tvTotal)).setText(String.valueOf(total));
            ((TextView) findViewById(R.id.tvSolucionados)).setText(String.valueOf(sol));
            ((TextView) findViewById(R.id.tvProceso)).setText(String.valueOf(proc));
            ((TextView) findViewById(R.id.tvPendientes)).setText(String.valueOf(pend));
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (escucha != null) {
            escucha.remove();
            escucha = null;
        }
    }
}
