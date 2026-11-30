package com.example.micampus;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;

// Pantalla 5: Mis reportes (el administrador ve todos). Se actualiza sola en tiempo real.
public class MisReportesActivity extends AppCompatActivity {

    ListView lvReportes;
    TextView tvVacio;
    ArrayList<Reporte> lista = new ArrayList<>();
    ReporteAdapter adaptador;
    ListenerRegistration escucha;
    boolean esAdmin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mis_reportes);

        lvReportes = findViewById(R.id.lvReportes);
        tvVacio = findViewById(R.id.tvVacio);
        esAdmin = Sesion.get(this, "rol").equals("admin");

        adaptador = new ReporteAdapter(this, lista);
        lvReportes.setAdapter(adaptador);

        ((TextView) findViewById(R.id.barraTitulo)).setText(esAdmin ? "Todos los reportes" : "Mis reportes");
        findViewById(R.id.barraIzq).setOnClickListener(v -> finish());

        View btnNuevo = findViewById(R.id.btnNuevo);
        if (esAdmin) {
            btnNuevo.setVisibility(View.GONE);
        }
        btnNuevo.setOnClickListener(v ->
                startActivity(new Intent(this, NuevoReporteActivity.class)));

        // Al tocar un reporte se abre su detalle (el id ahora es texto)
        lvReportes.setOnItemClickListener((padre, vista, posicion, id) -> {
            Reporte r = adaptador.getItem(posicion);
            if (r == null) return;
            Intent i = new Intent(this, DetalleReporteActivity.class);
            i.putExtra("id", r.id);
            startActivity(i);
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!esAdmin) {
            Notificador.revisarAvisos(this);
        }
        // Escucha en tiempo real: se ejecuta cada vez que cambia un reporte en Firestore
        String correo = esAdmin ? null : Sesion.get(this, "correo");
        escucha = FirestoreRepo.escucharReportes(correo, datos -> {
            adaptador.clear();
            adaptador.addAll(datos);
            tvVacio.setVisibility(datos.isEmpty() ? View.VISIBLE : View.GONE);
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
