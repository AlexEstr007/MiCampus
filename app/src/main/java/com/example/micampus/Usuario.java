package com.example.micampus;

// Datos de un usuario (documento de la coleccion "usuarios" en Firestore)
public class Usuario {
    public String nombre;
    public String correo;
    public String rol;          // "alumno" o "admin"
    public boolean activo = true;
    public int totalReportes;   // se calcula al mostrar la lista
}
