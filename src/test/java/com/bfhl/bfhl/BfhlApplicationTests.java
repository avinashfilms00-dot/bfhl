package com.bfhl.bfhl;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "bfhl.webhook.enabled=false")
class BfhlApplicationTests {

	@Test
	void contextLoads() {
	}

}
