package com.deliverfood;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.net.CookieManager;
import java.net.HttpCookie;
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

    @Test
    void login_afterFiveWrongPasswords_shouldBeBlockedEvenWithTheRightPassword() throws Exception {
        String email = newEmail();
        postJson("/signup", signUpBody(email));

        for (int i = 0; i < 5; i++) {
            assertEquals(401, logIn(email, "wrong"));
        }

        assertEquals(429, logIn(email, "pass1234"));
        assertEquals(401, get("/me").statusCode());
    }

    @Test
    void login_whenUnknownEmailFailsRepeatedly_shouldBeBlockedTheSameWay() throws Exception {
        String email = newEmail();

        for (int i = 0; i < 5; i++) {
            assertEquals(401, logIn(email, "wrong"));
        }

        assertEquals(429, logIn(email, "wrong"));
    }

    @Test
    void login_afterASuccessfulLogin_shouldForgetEarlierFailures() throws Exception {
        String email = newEmail();
        postJson("/signup", signUpBody(email));

        for (int round = 0; round < 3; round++) {
            for (int i = 0; i < 4; i++) {
                assertEquals(401, logIn(email, "wrong"));
            }
            assertEquals(200, logIn(email, "pass1234"));
        }
    }

    @Test
    void login_whenAnotherAccountIsBlocked_shouldNotAffectThisOne() throws Exception {
        String blocked = newEmail();
        String other = newEmail();
        postJson("/signup", signUpBody(other));
        for (int i = 0; i < 6; i++) {
            logIn(blocked, "wrong");
        }

        assertEquals(200, logIn(other, "pass1234"));
    }

    @Test
    void post_withoutCsrfToken_shouldReturn403() throws Exception {
        signUpAndLogIn();

        assertEquals(403, post("/cart", "application/json", "{\"menu_id\": 1}", null));
        assertEquals(403, post("/cart", "application/json", "{\"menu_id\": 1}", "not-the-token"));
        assertEquals(200, postJson("/cart", "{\"menu_id\": 1}"));
    }

    @Test
    void signUpAndLogin_withoutCsrfToken_shouldReturn403() throws Exception {
        String email = newEmail();

        assertEquals(403, post("/signup", "application/json", signUpBody(email), null));
        assertEquals(201, postJson("/signup", signUpBody(email)));
        assertEquals(403, post("/login", "application/x-www-form-urlencoded",
                "username=" + email + "&password=pass1234", null));
    }

    @Test
    void logout_withoutCsrfToken_shouldReturn403() throws Exception {
        signUpAndLogIn();

        assertEquals(403, post("/logout", "application/json", "", null));
        assertEquals(200, get("/me").statusCode());
    }

    @Test
    void login_shouldHandOutANewCsrfTokenSoTheNextPostWorksImmediately() throws Exception {
        signUpAndLogIn();

        // no request in between that could set the cookie: the token must come with the login response itself
        String token = tokenFromCookie().orElseThrow(() -> new AssertionError("no XSRF-TOKEN cookie after login"));

        assertEquals(200, post("/cart", "application/json", "{\"menu_id\": 1}", token));
    }

    private int logIn(String email, String password) throws IOException, InterruptedException {
        return post("/login", "application/x-www-form-urlencoded", "username=" + email + "&password=" + password);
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
        return post(path, contentType, body, csrfToken());
    }

    private int post(String path, String contentType, String body, String csrfToken)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (csrfToken != null) {
            request.header("X-XSRF-TOKEN", csrfToken);
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    // the server hands out the token as a cookie on any request, and the client sends it back as a header
    private String csrfToken() throws IOException, InterruptedException {
        get("/me");
        return tokenFromCookie().orElseThrow(() -> new AssertionError("the server did not set an XSRF-TOKEN cookie"));
    }

    private java.util.Optional<String> tokenFromCookie() {
        CookieManager cookies = (CookieManager) client.cookieHandler().orElseThrow();
        return cookies.getCookieStore().getCookies().stream()
                .filter(cookie -> cookie.getName().equals("XSRF-TOKEN"))
                .map(HttpCookie::getValue)
                .findFirst();
    }
}
