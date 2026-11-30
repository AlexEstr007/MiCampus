package com.example.micampus;

// Clase sencilla que guarda los datos de un reporte
public class Reporte {
    public String id;      // id del documento en Firestore
    public String correo;      // quien lo creo
    public String categoria;
    public String descripcion;
    public String estado;      // Pendiente, En proceso, Solucionado
    public int calificacion;   // 0 a 5
    public String fecha;
    public long creadoMs;      // para ordenar (mas reciente primero)
}
