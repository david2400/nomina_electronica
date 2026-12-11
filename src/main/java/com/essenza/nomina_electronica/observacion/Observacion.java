package com.essenza.nomina_electronica.observacion;

import java.time.LocalDateTime;

public record Observacion(long id, Long solicitudId, int anio, int mes, String empleado, String etapa,
        TipoObservacion tipo, String mensaje, LocalDateTime fecha) {
}
