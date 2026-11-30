package com.example.micampus;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.RatingBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.Arrays;

// Detalle / editar reporte (datos de Firestore)
public class DetalleReporteActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detalle_reporte);

        ((TextView) findViewById(R.id.barraTitulo)).setText("Detalle del reporte");
        findViewById(R.id.barraIzq).setOnClickListener(v -> finish());

        String id = getIntent().getStringExtra("id");
        if (id == null) {
            finish();
            return;
        }

        FirestoreRepo.obtenerReporte(id, new FirestoreRepo.Callback<Reporte>() {
            @Override
            public void ok(Reporte r) {
                if (r == null) {   // por si el reporte ya no existe
                    finish();
                    return;
                }
                mostrar(r);
            }

            @Override
            public void error(String mensaje) {
                Toast.makeText(DetalleReporteActivity.this, "No se pudo cargar el reporte",
                        Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }

    private void mostrar(Reporte r) {
        final String id = r.id;
        final String miCorreo = Sesion.get(this, "correo");

        ((TextView) findViewById(R.id.tvCategoria)).setText(
                ReporteAdapter.icono(r.categoria) + "  " + r.categoria);
        ((TextView) findViewById(R.id.tvInfo)).setText(r.fecha + "  ·  " + r.correo);
        ((TextView) findViewById(R.id.tvDescripcion)).setText(r.descripcion);

        // Lista desplegable de estados
        Spinner spEstado = findViewById(R.id.spEstado);
        String[] estados = {"Pendiente", "En proceso", "Solucionado"};
        spEstado.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, estados));
        spEstado.setSelection(Math.max(0, Arrays.asList(estados).indexOf(r.estado)));

        // Solo el administrador puede cambiar el estado
        boolean esAdmin = Sesion.get(this, "rol").equals("admin");
        spEstado.setEnabled(esAdmin);

        RatingBar rbCalificacion = findViewById(R.id.rbCalificacion);
        rbCalificacion.setRating(r.calificacion);

        findViewById(R.id.btnActualizar).setOnClickListener(v -> {
            String nuevoEstado = spEstado.getSelectedItem().toString();
            FirestoreRepo.actualizarReporte(id, nuevoEstado, (int) rbCalificacion.getRating());
            // Si el admin cambio el estado, se avisa al alumno por la API externa (ntfy)
            if (esAdmin && !nuevoEstado.equals(r.estado)) {
                Notificador.avisarCambioEstado(this, r, nuevoEstado);
                FirestoreRepo.registrarBitacora("Cambio de estado", miCorreo,
                        r.categoria + " de " + r.correo + ": " + r.estado + " → " + nuevoEstado);
                Analitica.evento(this, "cambio_estado", "estado", nuevoEstado);
            }
            if (!esAdmin && rbCalificacion.getRating() > 0) {
                Analitica.evento(this, "calificacion_atencion", "estrellas",
                        String.valueOf((int) rbCalificacion.getRating()));
            }
            Toast.makeText(this, "Reporte actualizado", Toast.LENGTH_SHORT).show();
            finish();
        });

        findViewById(R.id.btnEliminar).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Eliminar reporte")
                        .setMessage("¿Seguro que quieres eliminar este reporte?")
                        .setPositiveButton("Eliminar", (dialogo, cual) -> {
                            FirestoreRepo.eliminarReporte(id);
                            FirestoreRepo.registrarBitacora("Reporte eliminado", miCorreo,
                                    r.categoria + " de " + r.correo);
                            Toast.makeText(this, "Reporte eliminado", Toast.LENGTH_SHORT).show();
                            finish();
                        })
                        .setNegativeButton("Cancelar", null)
                        .show());
    }
}
