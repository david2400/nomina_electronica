package com.essenza.nomina_electronica.solicitud.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.essenza.nomina_electronica.solicitud.TipoSolicitud;

class SolicitudTest {

    @Test
    void porcentajeRedondeaHaciaAbajo() {
        assertThat(con(EstadoSolicitud.EN_PROCESO, 3, 1).porcentaje()).isEqualTo(33);
        assertThat(con(EstadoSolicitud.EN_PROCESO, 8, 8).porcentaje()).isEqualTo(100);
    }

    @Test
    void sinTotalEsCeroMientrasEstaActiva() {
        assertThat(con(EstadoSolicitud.EN_PROCESO, 0, 0).porcentaje()).isZero();
        assertThat(con(EstadoSolicitud.TERMINADA, 0, 0).porcentaje()).isEqualTo(100);
    }

    private static Solicitud con(EstadoSolicitud estado, int total, int procesados) {
        return new Solicitud(1, 2026, 11, TipoSolicitud.MASIVA, estado, "david", total, procesados, 0, null, null,
                null, null, null, null);
    }
}
