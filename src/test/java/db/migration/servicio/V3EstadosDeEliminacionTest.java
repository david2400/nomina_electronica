package db.migration.servicio;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class V3EstadosDeEliminacionTest {

    @Test
    void soloCambiaLosCheckDondeMySqlLosHaceCumplir() {
        assertThat(V3__estados_de_eliminacion.cumpleChecks("MySQL", "5.7.44-log")).isFalse();
        assertThat(V3__estados_de_eliminacion.cumpleChecks("MySQL", "8.0.15")).isFalse();
        assertThat(V3__estados_de_eliminacion.cumpleChecks("MySQL", "8.0.16")).isTrue();
        assertThat(V3__estados_de_eliminacion.cumpleChecks("MySQL", "8.4.3")).isTrue();
        assertThat(V3__estados_de_eliminacion.cumpleChecks("MySQL", "5.5.5-10.11.6-MariaDB")).isFalse();
    }
}
