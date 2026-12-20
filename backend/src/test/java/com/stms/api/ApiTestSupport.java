package com.stms.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import com.stms.config.AdminBootstrap;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Base class of the API integration tests: full Spring context, real security filter chain,
 * controllers, entities and Flyway schema. The database is cleaned and migrated before each test
 * so tests are independent.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class ApiTestSupport {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper json;

    @Autowired
    private Flyway flyway;

    @Autowired
    private AdminBootstrap adminBootstrap;

    protected static final String PASSWORD = "Passw0rd!";

    @BeforeEach
    void resetDatabase() {
        flyway.clean();
        flyway.migrate();
        ApplicationArguments args = new DefaultApplicationArguments();
        adminBootstrap.run(args);
    }

    /** Executes a request and returns status + parsed body. */
    protected Res call(String method, String url, String token, Object body) throws Exception {
        MockHttpServletRequestBuilder req = switch (method) {
            case "GET" -> get(url);
            case "POST" -> post(url);
            case "PUT" -> put(url);
            case "DELETE" -> delete(url);
            default -> throw new IllegalArgumentException(method);
        };
        if (token != null) req.header("Authorization", "Bearer " + token);
        if (body != null) req.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        MvcResult r = mvc.perform(req).andReturn();
        String content = r.getResponse().getContentAsString();
        JsonNode node = content.isBlank() || !r.getResponse().getContentType().contains("json")
                ? json.nullNode() : json.readTree(content);
        return new Res(r.getResponse().getStatus(), node, r.getResponse().getContentAsByteArray());
    }

    protected record Res(int status, JsonNode body, byte[] raw) {
        long id() {
            return body.get("id").asLong();
        }
    }

    protected String login(String email, String password) throws Exception {
        Res r = call("POST", "/api/auth/login", null, Map.of("email", email, "password", password));
        if (r.status() != 200) throw new AssertionError("login failed for " + email + ": " + r.body());
        return r.body().get("token").asText();
    }

    protected String admin() throws Exception {
        return login("admin@test.io", "Admin12345");
    }

    /** Registers an account and returns [userId, token]. */
    protected Object[] register(String name, String email) throws Exception {
        Res r = call("POST", "/api/auth/register", null, Map.of("fullName", name, "email", email, "password", PASSWORD));
        if (r.status() != 201) throw new AssertionError("register failed: " + r.body());
        return new Object[]{r.body().get("user").get("id").asLong(), r.body().get("token").asText()};
    }

    protected long roleId(String admin, String name) throws Exception {
        for (JsonNode role : call("GET", "/api/roles", admin, null).body()) {
            if (role.get("name").asText().equals(name)) return role.get("id").asLong();
        }
        throw new AssertionError("role " + name);
    }
}
