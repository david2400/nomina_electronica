package com.essenza.nomina_electronica.solicitud.dominio;

import java.time.LocalDateTime;

public record EmpleadoSolicitud(String empleado, EstadoEmpleado estado, String mensaje, LocalDateTime fechaFin) {
}
