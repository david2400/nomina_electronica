package com.essenza.nomina_electronica.registro.infraestructura;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** Tabla registro (creada por Flyway, validada por Hibernate). */
@Entity
@Table(name = "registro",
        uniqueConstraints = @UniqueConstraint(name = "uq_registro_periodo_empleado", columnNames = { "anio", "mes", "empleado" }))
public class RegistroEntidad {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Integer anio;

    @Column(nullable = false)
    private Integer mes;

    @Column(nullable = false, length = 20)
    private String empleado;

    @Column(nullable = false, length = 20)
    private String estado;

    @Column(name = "version_vigente", nullable = false)
    private Integer versionVigente;

    @Column(name = "version_enviada")
    private Integer versionEnviada;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion;

    @Column(name = "fecha_actualizacion", nullable = false)
    private LocalDateTime fechaActualizacion;

    protected RegistroEntidad() {
    }
}
