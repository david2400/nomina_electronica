package com.essenza.nomina_electronica.parametrizacion.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.essenza.nomina_electronica.parametrizacion.Destino;

class CambioConceptoTest {

    @Test
    void validaSubtipoPorcentajePeriodoMotivoYAutor() {
        assertThatThrownBy(() -> CambioConcepto.crear(5, Destino.HORA_EXTRA, "9", null, 2026, 7, "", null))
                .isInstanceOf(CambioInvalidoException.class)
                .hasMessageContaining("subtipo entre")
                .hasMessageContaining("porcentaje mayor o igual a 0")
                .hasMessageContaining("motivo es obligatorio")
                .hasMessageContaining("autor es obligatorio");
        assertThatThrownBy(() -> CambioConcepto.crear(12, Destino.TRANSPORTE, "1", BigDecimal.ONE, 2022, 12, "x", "y"))
                .hasMessageContaining("no lleva subtipo").hasMessageContaining("no lleva porcentaje")
                .hasMessageContaining("empieza en 2023-01");
        assertThatThrownBy(() -> CambioConcepto.crear(12, null, "1", null, 2026, 13, "x", "y"))
                .hasMessageContaining("no se envía subtipo").hasMessageContaining("Periodo inválido");
    }

    @Test
    void cambioValido() {
        CambioConcepto c = CambioConcepto.crear(5, Destino.HORA_EXTRA, "5", new BigDecimal("90"), 2026, 7,
                " Recargo dominical 90 % ", "david");
        assertThat(c.desde()).isEqualTo(202607);
        assertThat(c.motivo()).isEqualTo("Recargo dominical 90 %");
        assertThat(Periodo.anterior(202601)).isEqualTo(202512);
    }
}
