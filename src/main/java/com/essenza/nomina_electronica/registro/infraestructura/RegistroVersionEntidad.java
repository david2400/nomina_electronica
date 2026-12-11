package com.essenza.nomina_electronica.registro.infraestructura;

import java.io.Serializable;
import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Tabla registro_version (creada por Flyway, validada por Hibernate). */
@Entity
@Table(name = "registro_version")
public class RegistroVersionEntidad {

    @Embeddable
    public record Llave(
            @Column(name = "registro_id", nullable = false) Long registroId,
            @Column(nullable = false) Integer version) implements Serializable {
    }

    @EmbeddedId
    private Llave llave;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 64)
    private String huella;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private String contenido;

    @Column(name = "solicitud_id")
    private Long solicitudId;

    @Column(nullable = false)
    private LocalDateTime fecha;

    protected RegistroVersionEntidad() {
    }
}
