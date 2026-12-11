package com.essenza.nomina_electronica.observacion.infraestructura;

import java.time.LocalDateTime;


import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Tabla observacion (creada por Flyway, validada por Hibernate). */
@Entity
@Table(name = "observacion")
public class ObservacionEntidad {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "solicitud_id")
    private Long solicitudId;

    @Column(nullable = false)
    private Integer anio;

    @Column(nullable = false)
    private Integer mes;

    @Column(length = 20)
    private String empleado;

    @Column(nullable = false, length = 50)
    private String etapa;

    @Column(nullable = false, length = 30)
    private String tipo;

    @Column(nullable = false, length = 4000)
    private String mensaje;

    @Column(nullable = false)
    private LocalDateTime fecha;

    protected ObservacionEntidad() {
    }
}
