package com.example.resilient_api;

import com.example.resilient_api.domain.api.TechnologyServicePort;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(classes = TecnologiaApiApplication.class, properties = {
		"spring.r2dbc.url=r2dbc:mysql://localhost:3306/technology_test",
		"spring.r2dbc.username=test",
		"spring.r2dbc.password=test",
		"spring.sql.init.mode=never"
})
class TecnologiaApiApplicationTests {

	@Autowired
	private TechnologyServicePort technologyServicePort;

	@Test
	void contextLoads() {
	}

}
