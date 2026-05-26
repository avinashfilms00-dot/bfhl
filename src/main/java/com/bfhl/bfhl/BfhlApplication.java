package com.bfhl.bfhl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@SpringBootApplication
public class BfhlApplication {

	public static void main(String[] args) {
		SpringApplication.run(BfhlApplication.class, args);
	}

}

@Component
class WebhookSubmissionRunner implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(WebhookSubmissionRunner.class);

	private static final String GENERATE_WEBHOOK_URL =
			"https://bfhldevapigw.healthrx.co.in/hiring/generateWebhook/JAVA";

	private static final String FALLBACK_SUBMIT_URL =
			"https://bfhldevapigw.healthrx.co.in/hiring/testWebhook/JAVA";

	private static final String FINAL_QUERY = """
			SELECT e.EMP_ID,
			       e.FIRST_NAME,
			       e.LAST_NAME,
			       d.DEPARTMENT_NAME,
			       COUNT(y.EMP_ID) AS YOUNGER_EMPLOYEES_COUNT
			FROM EMPLOYEE e
			JOIN DEPARTMENT d
			  ON d.DEPARTMENT_ID = e.DEPARTMENT
			LEFT JOIN EMPLOYEE y
			  ON y.DEPARTMENT = e.DEPARTMENT
			 AND y.DOB > e.DOB
			GROUP BY e.EMP_ID,
			         e.FIRST_NAME,
			         e.LAST_NAME,
			         d.DEPARTMENT_NAME
			ORDER BY e.EMP_ID DESC
			""";

	private final RestTemplate restTemplate;
	private final boolean enabled;

	WebhookSubmissionRunner(@Value("${bfhl.webhook.enabled:true}") boolean enabled) {
		this.restTemplate = new RestTemplate();
		this.enabled = enabled;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (!enabled) {
			log.info("BFHL webhook startup flow is disabled.");
			return;
		}

		GenerateWebhookResponse response = generateWebhook();
		submitFinalQuery(response);
	}

	private GenerateWebhookResponse generateWebhook() {
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.APPLICATION_JSON);

		GenerateWebhookRequest request = new GenerateWebhookRequest(
				"John Doe",
				"REG12347",
				"john@example.com");

		GenerateWebhookResponse response = restTemplate.postForObject(
				GENERATE_WEBHOOK_URL,
				new HttpEntity<>(request, headers),
				GenerateWebhookResponse.class);

		if (response == null || response.accessToken() == null || response.accessToken().isBlank()) {
			throw new IllegalStateException("Generate webhook response did not include an accessToken.");
		}

		log.info("Generated BFHL webhook successfully.");
		return response;
	}

	private void submitFinalQuery(GenerateWebhookResponse response) {
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.APPLICATION_JSON);
		headers.set(HttpHeaders.AUTHORIZATION, response.accessToken());

		String submitUrl = response.webhook() == null || response.webhook().isBlank()
				? FALLBACK_SUBMIT_URL
				: response.webhook();

		restTemplate.postForEntity(
				submitUrl,
				new HttpEntity<>(new FinalQueryRequest(FINAL_QUERY), headers),
				String.class);

		log.info("Submitted BFHL final SQL query successfully.");
	}
}

record GenerateWebhookRequest(String name, String regNo, String email) {
}

record GenerateWebhookResponse(String webhook, String accessToken) {
}

record FinalQueryRequest(String finalQuery) {
}
