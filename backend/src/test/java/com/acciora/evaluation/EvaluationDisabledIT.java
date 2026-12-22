package com.acciora.evaluation;

import com.acciora.auth.persistence.UserRepository;
import com.acciora.auth.application.TokenService;
import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.evaluation.application.EvaluationActorService;
import com.acciora.testsupport.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class EvaluationDisabledIT extends IntegrationTestSupport {

	@Autowired private MockMvc mvc;
	@Autowired private UserRepository users;
	@Autowired private TokenService tokens;
	@Autowired private ApplicationContext context;

	@Test
	void shouldNotExposeActorGenerationByDefault() throws Exception {
		long before = users.count();
		mvc.perform(post("/api/eval/actors").contentType("application/json").content("""
				{"riders":1,"restaurants":1,"customers":1,"near":{"lat":21.1458,"lng":79.0882},"rider_capacity":2}
				""")).andExpect(status().isNotFound());
		assertEquals(before, users.count());
	}

	@Test
	@Transactional
	void shouldRegisterNoProvisioningServiceEvenForAdministrators() throws Exception {
		org.junit.jupiter.api.Assertions.assertTrue(context.getBeansOfType(EvaluationActorService.class).isEmpty());
		User admin = users.save(new User(java.util.UUID.randomUUID() + "@example.com", "unused", Role.ADMIN, true));
		mvc.perform(post("/api/eval/actors").header("Authorization", "Bearer " + tokens.issue(admin, admin.getId()))
				.contentType("application/json").content("""
				{"riders":1,"restaurants":1,"customers":1,"near":{"lat":21.1458,"lng":79.0882},"rider_capacity":2}
				""")).andExpect(status().isNotFound());
	}
}
