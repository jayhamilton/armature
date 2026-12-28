package com.addf.backend.armature.identity.internal.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

/**
 * The issuer's own pages, in the look of the web hosts' sign in card: the sign in page, the consent a device asks for
 * when someone signs in for the command line or an MCP client (the device flow), and the page after it. Spring
 * Security still handles what the forms post; this only draws them, in place of the pages Spring Security generates.
 *
 * <p>The pages take a password or a decision, so they load nothing: no script, and no style or font from another
 * address. They share one frame, {@code sign-in/sign-in.html}, and fill it from {@code sign-in/parts/}.
 */
@PrimaryAdapter
@RestController
@Hidden
public class SignInPageController {

    /** Where the device flow shows its consent; the issuer's configuration points the endpoint here. */
    public static final String DEVICE_CONSENT = "/oauth2/consent";

    /** Where the device flow ends, signed in or not; the issuer's configuration sends the browser here. */
    public static final String DEVICE_DONE = "/oauth2/device-signed-in";

    private static final String CONTENT_SECURITY_POLICY =
            "default-src 'none'; style-src 'unsafe-inline'; base-uri 'none'; frame-ancestors 'none'";

    /** What each scope lets a client do, in the words the consent page uses. */
    private static final Map<String, String> SCOPES = Map.of(
            "openid", "Know who you are in Armature",
            "profile", "Read your name and email address");

    private final String frame;
    private final String signInForm;
    private final String deviceConsent;
    private final RegisteredClientRepository clients;

    SignInPageController(@Value("${armature.help-url}") String helpUrl, RegisteredClientRepository clients)
            throws IOException {
        this.frame = read("sign-in/sign-in.html").replace("{{helpUrl}}", HtmlUtils.htmlEscape(helpUrl));
        this.signInForm = read("sign-in/parts/sign-in-form.html");
        this.deviceConsent = read("sign-in/parts/device-consent.html");
        this.clients = clients;
    }

    @GetMapping("/login")
    ResponseEntity<String> signIn(HttpServletRequest request, CsrfToken csrf) {
        String form = signInForm.replace("{{action}}", HtmlUtils.htmlEscape(request.getContextPath() + "/login"))
                .replace("{{csrfName}}", HtmlUtils.htmlEscape(csrf.getParameterName()))
                .replace("{{csrfToken}}", HtmlUtils.htmlEscape(csrf.getToken()));
        return page("Sign in to Armature", "Sign in to continue", message(request), form);
    }

    /**
     * The device flow's consent: which client asks, the code to compare with the one it shows, and what it may do.
     * The issuer sends the browser here with the request's {@code client_id}, {@code state}, {@code user_code}, and
     * {@code scope}; Allow posts them back with the scopes, Cancel without.
     */
    @GetMapping(DEVICE_CONSENT)
    ResponseEntity<String> deviceConsent(HttpServletRequest request, CsrfToken csrf,
            @RequestParam("client_id") String clientId, @RequestParam String state,
            @RequestParam("user_code") String userCode, @RequestParam(defaultValue = "") String scope) {
        List<String> scopes = Arrays.stream(scope.split(" ")).filter(name -> !name.isBlank()).toList();
        String list = scopes.stream().map(name -> "<li>" + HtmlUtils.htmlEscape(SCOPES.getOrDefault(name, name)) + "</li>")
                .collect(Collectors.joining());
        String inputs = scopes.stream()
                .map(name -> "<input type=\"hidden\" name=\"scope\" value=\"" + HtmlUtils.htmlEscape(name) + "\">")
                .collect(Collectors.joining());
        String body = deviceConsent.replace("{{client}}", HtmlUtils.htmlEscape(clientName(clientId)))
                .replace("{{scopes}}", list)
                .replace("{{scopeInputs}}", inputs)
                .replace("{{action}}", HtmlUtils.htmlEscape(request.getContextPath() + "/oauth2/device_verification"))
                .replace("{{clientId}}", HtmlUtils.htmlEscape(clientId))
                .replace("{{state}}", HtmlUtils.htmlEscape(state))
                .replace("{{userCode}}", HtmlUtils.htmlEscape(userCode))
                .replace("{{csrfName}}", HtmlUtils.htmlEscape(csrf.getParameterName()))
                .replace("{{csrfToken}}", HtmlUtils.htmlEscape(csrf.getToken()));
        return page("Allow access to Armature", "Allow access", "", body);
    }

    /** The end of the device flow: the device can carry on, or the request was cancelled or its code not accepted. */
    @GetMapping(DEVICE_DONE)
    ResponseEntity<String> deviceDone(HttpServletRequest request) {
        if (request.getParameter("error") != null) {
            return page("Not signed in to Armature", "Not signed in",
                    "<p class=\"login-message\" role=\"alert\">The request was cancelled, or its code was not accepted."
                            + " Start again on your device.</p>", "");
        }
        return page("Signed in to Armature", "You are signed in",
                "<p class=\"login-message\" role=\"status\">You can go back to your device. It finishes signing in"
                        + " by itself.</p>", "");
    }

    private ResponseEntity<String> page(String title, String subtitle, String message, String body) {
        String html = frame.replace("{{title}}", HtmlUtils.htmlEscape(title))
                .replace("{{subtitle}}", HtmlUtils.htmlEscape(subtitle))
                .replace("{{message}}", message)
                // Last, so that nothing in the filled parts is read as a placeholder.
                .replace("{{body}}", body);
        return ResponseEntity.ok()
                .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                .header("Content-Security-Policy", CONTENT_SECURITY_POLICY)
                .body(html);
    }

    /** The client's name as registered, or its id when it has none of its own. */
    private String clientName(String clientId) {
        RegisteredClient client = clients.findByClientId(clientId);
        if (client == null || client.getClientName() == null || client.getClientName().equals(client.getId())) {
            return clientId;
        }
        return client.getClientName();
    }

    /** What Spring Security says in the address: the last try failed, or the person signed out. */
    private static String message(HttpServletRequest request) {
        if (request.getParameter("error") != null) {
            return "<p class=\"login-message\" role=\"alert\">Username or password is incorrect.</p>";
        }
        if (request.getParameter("logout") != null) {
            return "<p class=\"login-message\" role=\"status\">You have been signed out.</p>";
        }
        return "";
    }

    private static String read(String path) throws IOException {
        return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
    }
}
