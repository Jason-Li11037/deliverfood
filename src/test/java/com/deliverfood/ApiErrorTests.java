package com.deliverfood;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// talks to the running server over real HTTP, so the security filters and the /error dispatch behave as in production
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("dev")
class ApiErrorTests {

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();

    @Test
    void signUp_whenEmailAlreadyRegistered_shouldReturn409() throws Exception {
        String body = signUpBody(newEmail());

        assertEquals(201, postJson("/signup", body));
        assertEquals(409, postJson("/signup", body));
    }

    @Test
    void signUp_whenEmailMissing_shouldReturn400() throws Exception {
        assertEquals(400, postJson("/signup", "{\"password\": \"pass1234\"}"));
    }

    @Test
    void addToCart_whenMenuItemUnknown_shouldReturn404() throws Exception {
        signUpAndLogIn();

        assertEquals(404, postJson("/cart", "{\"menu_id\": 999999}"));
    }

    @Test
    void addToCart_whenMenuIdMissing_shouldReturn400() throws Exception {
        signUpAndLogIn();

        assertEquals(400, postJson("/cart", "{}"));
    }

    @Test
    void me_whenNotSignedIn_shouldReturn401() throws Exception {
        assertEquals(401, get("/me").statusCode());
    }

    @Test
    void me_whenSignedIn_shouldReturnTheUserWithoutThePassword() throws Exception {
        signUpAndLogIn();

        HttpResponse<String> response = get("/me");

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"first_name\":\"Test\""));
        assertFalse(response.body().contains("password"));
    }

    @Test
    void login_whenEmailTypedWithDifferentCase_shouldStillSignIn() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        assertEquals(201, postJson("/signup", signUpBody("Mixed." + email.toUpperCase())));

        assertEquals(200, post("/login", "application/x-www-form-urlencoded",
                "username=MIXED." + email.toUpperCase() + "&password=pass1234"));
        assertTrue(get("/me").body().contains("\"email\":\"mixed." + email + "\""));
    }

    @Test
    void signUp_whenEmailDiffersOnlyByCase_shouldReturn409() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        assertEquals(201, postJson("/signup", signUpBody(email)));

        assertEquals(409, postJson("/signup", signUpBody(email.toUpperCase())));
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private void signUpAndLogIn() throws IOException, InterruptedException {
        String email = newEmail();
        postJson("/signup", signUpBody(email));
        assertEquals(200, post("/login", "application/x-www-form-urlencoded",
                "username=" + email + "&password=pass1234"));
    }

    private String newEmail() {
        return UUID.randomUUID() + "@example.com";
    }

    private String signUpBody(String email) {
        return "{\"email\": \"" + email + "\", \"password\": \"pass1234\", \"first_name\": \"Test\", \"last_name\": \"User\"}";
    }

    private int postJson(String path, String body) throws IOException, InterruptedException {
        return post(path, "application/json", body);
    }

    private int post(String path, String contentType, String body) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
