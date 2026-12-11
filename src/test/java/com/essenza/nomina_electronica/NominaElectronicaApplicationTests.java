package com.essenza.nomina_electronica;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;

@EnabledIfEnvironmentVariable(named = "SERVICIO_TEST_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "NOMINAEL_TEST_URL", matches = ".+")
@SpringBootTest
class NominaElectronicaApplicationTests extends PruebaConBases {

	@Test
	void contextLoads() {
	}

}
