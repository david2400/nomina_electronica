package com.essenza.nomina_electronica.solicitud.infraestructura;

import java.io.Serializable;
import java.time.LocalDateTime;


import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Tabla solicitud_empleado (creada por Flyway, validada por Hibernate). */
@Entity
@Table(name = "solicitud_empleado")
public class SolicitudEmpleadoEntidad {

    @Embeddable
    public record Llave(
            @Column(name = "solicitud_id", nullable = false) Long solicitudId,
            @Column(nullable = false, length = 20) String empleado) implements Serializable {
    }

    @EmbeddedId
    private Llave llave;

    @Column(nullable = false, length = 20)
    private String estado;

    @Column(length = 1000)
    private String mensaje;

    @Column(name = "fecha_fin")
    private LocalDateTime fechaFin;

    protected SolicitudEmpleadoEntidad() {
    }
}
