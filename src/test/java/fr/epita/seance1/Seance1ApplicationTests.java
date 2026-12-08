package fr.epita.seance1;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "spring.ai.mistralai.api-key=test-key"
})
class Seance1ApplicationTests {

	@Test
	void contextLoads() {
	}

}
