package com.essenza.nomina_electronica;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/**
 * Falla si un módulo usa clases internas de otro (por ejemplo, si algo fuera de envio
 * intenta escribir en NOMINAEL). No necesita base de datos.
 */
class ModularityTests {

    private final ApplicationModules modules = ApplicationModules.of(NominaElectronicaApplication.class);

    @Test
    void respetaLasFronterasEntreModulos() {
        modules.verify();
    }

    @Test
    void generaDocumentacionDeModulos() {
        new Documenter(modules).writeDocumentation();
    }
}
