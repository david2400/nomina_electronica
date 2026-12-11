package com.essenza.nomina_electronica.solicitud.infraestructura;

import java.time.LocalDateTime;


import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Tabla solicitud. La estructura la crea Flyway (V1__solicitud.sql); Hibernate la valida al
 * arrancar contra esta entidad. Los cambios de estado se hacen en {@link SolicitudRepositorio}
 * con UPDATE condicionados, para que sean atómicos.
 */
@Entity
@Table(name = "solicitud")
public class SolicitudEntidad {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Integer anio;

    @Column(nullable = false)
    private Integer mes;

    @Column(nullable = false, length = 20)
    private String tipo;

    @Column(nullable = false, length = 30)
    private String estado;

    private Boolean activa;

    @Column(nullable = false, length = 100)
    private String solicitante;

    @Column(nullable = false)
    private Integer total;

    @Column(nullable = false)
    private Integer procesados;

    @Column(name = "con_errores", nullable = false)
    private Integer conErrores;

    @Column(length = 100)
    private String etapa;

    @Column(name = "mensaje_error", length = 2000)
    private String mensajeError;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion;

    @Column(name = "fecha_inicio")
    private LocalDateTime fechaInicio;

    @Column(name = "fecha_fin")
    private LocalDateTime fechaFin;

    @Column(name = "ultimo_avance")
    private LocalDateTime ultimoAvance;

    protected SolicitudEntidad() {
    }
}
