package com.essenza.nomina_electronica.solicitud.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.essenza.nomina_electronica.solicitud.TipoSolicitud;

class NuevaSolicitudTest {

    @Test
    void individualQuitaEspaciosYRepetidos() {
        NuevaSolicitud s = NuevaSolicitud.crear(2026, 11, TipoSolicitud.INDIVIDUAL, " david ",
                List.of(" 101", "102", "101 "));

        assertThat(s.empleados()).containsExactly("101", "102");
        assertThat(s.solicitante()).isEqualTo("david");
    }

    @Test
    void masivaNoLlevaEmpleados() {
        assertThat(NuevaSolicitud.crear(2026, 11, TipoSolicitud.MASIVA, "david", null).empleados()).isEmpty();

        assertThatThrownBy(() -> NuevaSolicitud.crear(2026, 11, TipoSolicitud.MASIVA, "david", List.of("101")))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessageContaining("MASIVA");
    }

    @Test
    void individualSinEmpleadosEsInvalida() {
        assertThatThrownBy(() -> NuevaSolicitud.crear(2026, 11, TipoSolicitud.INDIVIDUAL, "david", List.of()))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessageContaining("al menos un empleado");
    }

    @Test
    void juntaTodosLosErrores() {
        SolicitudInvalidaException e = (SolicitudInvalidaException) catchThrowable(
                () -> NuevaSolicitud.crear(1999, 13, null, " ", Arrays.asList("ok", null)));

        assertThat(e.errores()).hasSize(5);
    }

    @Test
    void codigoDeEmpleadoMuyLargoEsInvalido() {
        assertThatThrownBy(() -> NuevaSolicitud.crear(2026, 11, TipoSolicitud.INDIVIDUAL, "david",
                List.of("123456789012345678901")))
                .isInstanceOf(SolicitudInvalidaException.class);
    }

    @Test
    void limiteDeEmpleados() {
        List<String> muchos = IntStream.rangeClosed(1, NuevaSolicitud.MAXIMO_EMPLEADOS + 1)
                .mapToObj(String::valueOf).toList();

        assertThatThrownBy(() -> NuevaSolicitud.crear(2026, 11, TipoSolicitud.INDIVIDUAL, "david", muchos))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessageContaining("Máximo");
    }

    private static Throwable catchThrowable(Runnable r) {
        try {
            r.run();
            return null;
        } catch (Throwable t) {
            return t;
        }
    }

    @Test
    void envioPuedeLlevarListaONo() {
        assertThat(NuevaSolicitud.crear(2026, 11, TipoSolicitud.ENVIO, "david", List.of()).empleados()).isEmpty();
        assertThat(NuevaSolicitud.crear(2026, 11, TipoSolicitud.ENVIO, "david", List.of("101", "101")).empleados())
                .containsExactly("101");
    }

    @Test
    void eliminacionNecesitaLista() {
        assertThatThrownBy(() -> NuevaSolicitud.crear(2026, 11, TipoSolicitud.ELIMINACION, "david", List.of()))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessageContaining("ELIMINACION necesita la lista");
        assertThat(NuevaSolicitud.crear(2026, 11, TipoSolicitud.ELIMINACION, "david", List.of("101")).empleados())
                .containsExactly("101");
    }
}
