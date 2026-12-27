package com.addf.backend.armature.identity;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.CookieManager;
import java.net.ServerSocket;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * The backend for frontend sign in, over real HTTP, as a browser does it (SPEC-INC-01c, A3): the
 * board API sends the browser to sign in, the backend runs the authorization code flow with PKCE
 * against its own issuer, and the browser comes back with an HttpOnly session cookie that the board
 * API accepts. Runs on a fixed free port because the issuer's address must be known at startup.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
class BrowserSignInTest {

    private static final int PORT = freePort();
    private static final String BASE = "http://localhost:" + PORT;

    @DynamicPropertySource
    static void issuerAtThisPort(DynamicPropertyRegistry registry) {
        registry.add("server.port", () -> PORT);
        registry.add("armature.identity.issuer", () -> BASE);
    }

    private final CookieManager cookies = new CookieManager();
    private final HttpClient browser = HttpClient.newBuilder().cookieHandler(cookies)
            .followRedirects(HttpClient.Redirect.NEVER).build();
    private final List<String> visited = new ArrayList<>();

    @Test
    void aBrowserSignsInThroughTheIssuerAndComesBackToTheBoards() throws Exception {
        HttpResponse<String> response = follow(get("/board"));
        assertThat(visited).anySatisfy(url -> assertThat(url).contains("/oauth2/authorize")
                .contains("code_challenge=").contains("code_challenge_method=S256"));
        assertThat(response.uri().getPath()).isEqualTo("/login");

        Matcher csrf = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"").matcher(response.body());
        assertThat(csrf.find()).as(response.body()).isTrue();
        String form = "username=" + encode(SignedInClients.ALICE) + "&password=armature-demo&_csrf=" + encode(csrf.group(1));
        response = follow(HttpRequest.newBuilder(URI.create(BASE + "/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build());

        // Back where it started. The board API speaks JSON, so an HTML request gets 406; a JSON one,
        // carrying only the session cookie, gets the boards.
        assertThat(response.uri().getPath()).as(String.join("\n", visited)).isEqualTo("/board");
        response = browser.send(HttpRequest.newBuilder(URI.create(BASE + "/board")).header("Accept", "application/json")
                .GET().build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        assertThat(response.body()).startsWith("[");

        // A web host changes boards with the session cookie and the CSRF token the backend left in a
        // readable cookie: present from the first read, so the first change already carries it (INC-01d3).
        String token = cookies.getCookieStore().getCookies().stream().filter(cookie -> cookie.getName().equals("XSRF-TOKEN"))
                .findFirst().orElseThrow(() -> new AssertionError("no XSRF-TOKEN cookie")).getValue();
        HttpRequest.Builder create = HttpRequest.newBuilder(URI.create(BASE + "/board")).header("Accept", "application/json")
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString("{\"title\":\"From the web host\"}"));
        assertThat(browser.send(create.build(), HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(403);
        response = browser.send(create.header("X-XSRF-TOKEN", token).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
    }

    /** The sign in page is Armature's own, takes a password, and so loads nothing from anywhere. */
    @Test
    void theSignInPageIsArmaturesAndSaysWhenSigningInFailed() throws Exception {
        HttpResponse<String> page = browser.send(get("/login"), HttpResponse.BodyHandlers.ofString());
        assertThat(page.statusCode()).isEqualTo(200);
        String help = "<a class=\"login-help\" href=\"https://jayhamilton.github.io/armature/\" target=\"_blank\" "
                + "rel=\"noopener noreferrer\">Help documentation</a>";
        assertThat(page.body()).contains("Sign in to Armature", help);
        assertThat(page.body().replace(help, "")).as("the only outside address is a link, which loads nothing")
                .doesNotContain("{{", "role=\"alert\"", "<script", "http");
        assertThat(page.headers().firstValue("Content-Security-Policy")).hasValueSatisfying(
                policy -> assertThat(policy).contains("default-src 'none'", "frame-ancestors 'none'"));
        assertThat(page.headers().firstValue("Cache-Control")).hasValueSatisfying(
                cache -> assertThat(cache).contains("no-store"));

        Matcher csrf = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"").matcher(page.body());
        assertThat(csrf.find()).isTrue();
        String form = "username=nobody&password=wrong&_csrf=" + encode(csrf.group(1));
        HttpResponse<String> refused = follow(HttpRequest.newBuilder(URI.create(BASE + "/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build());
        assertThat(refused.uri().toString()).endsWith("/login?error");
        assertThat(refused.body()).contains("Username or password is incorrect.");
    }

    /**
     * The web hosts sign in through their dev server's proxy, so the browser comes back to the host's
     * own address (INC-01d3). The issuer accepts the configured ones, and only those.
     */
    @Test
    void theIssuerSendsTheBrowserBackOnlyToTheWebHostsItKnows() throws Exception {
        assertThat(authorize("http://localhost:4173").statusCode()).isEqualTo(302);
        assertThat(authorize("http://localhost:4173").headers().firstValue("Location")).hasValueSatisfying(
                location -> assertThat(location).endsWith("/login"));
        assertThat(authorize("http://localhost:4200").statusCode()).isEqualTo(302);
        assertThat(authorize("http://evil.example").statusCode()).isEqualTo(400);
    }

    /** Starts the authorization code flow at the issuer, as the backend does for a host at {@code origin}. */
    private HttpResponse<String> authorize(String origin) throws IOException, InterruptedException {
        String query = "response_type=code&client_id=armature-bff&scope=openid&state=s"
                + "&code_challenge=E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM&code_challenge_method=S256"
                + "&redirect_uri=" + encode(origin + "/login/oauth2/code/armature");
        return browser.send(HttpRequest.newBuilder(URI.create(BASE + "/oauth2/authorize?" + query))
                .header("Accept", "text/html").GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    /** Sends the request and follows redirects like a browser, recording every address on the way. */
    private HttpResponse<String> follow(HttpRequest request) throws IOException, InterruptedException {
        HttpResponse<String> response = browser.send(request, HttpResponse.BodyHandlers.ofString());
        visited.add(request.uri().toString());
        for (int hops = 0; response.statusCode() / 100 == 3 && hops < 10; hops++) {
            URI next = request.uri().resolve(response.headers().firstValue("Location").orElseThrow());
            request = HttpRequest.newBuilder(next).header("Accept", "text/html").GET().build();
            response = browser.send(request, HttpResponse.BodyHandlers.ofString());
            visited.add(next.toString());
        }
        return response;
    }

    private static HttpRequest get(String path) {
        return HttpRequest.newBuilder(URI.create(BASE + path)).header("Accept", "text/html").GET().build();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException noPort) {
            throw new IllegalStateException(noPort);
        }
    }
}
