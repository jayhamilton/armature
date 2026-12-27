package com.addf.backend.armature.identity.internal.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

/**
 * The issuer's sign in page, in the look of the web hosts' own sign in card. Spring Security still handles the form
 * it posts; this only draws it, in place of the page Spring Security generates.
 *
 * <p>The page takes a password, so it loads nothing: no script, and no style or font from another address.
 */
@PrimaryAdapter
@RestController
@Hidden
class SignInPageController {

    private static final String CONTENT_SECURITY_POLICY =
            "default-src 'none'; style-src 'unsafe-inline'; base-uri 'none'; frame-ancestors 'none'";

    private final String page;

    SignInPageController(@Value("${armature.help-url}") String helpUrl) throws IOException {
        this.page = new ClassPathResource("sign-in/sign-in.html").getContentAsString(StandardCharsets.UTF_8)
                .replace("{{helpUrl}}", HtmlUtils.htmlEscape(helpUrl));
    }

    @GetMapping("/login")
    ResponseEntity<String> signIn(HttpServletRequest request, CsrfToken csrf) {
        return ResponseEntity.ok()
                .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                .header("Content-Security-Policy", CONTENT_SECURITY_POLICY)
                .body(page.replace("{{message}}", message(request))
                        .replace("{{action}}", HtmlUtils.htmlEscape(request.getContextPath() + "/login"))
                        .replace("{{csrfName}}", HtmlUtils.htmlEscape(csrf.getParameterName()))
                        .replace("{{csrfToken}}", HtmlUtils.htmlEscape(csrf.getToken())));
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
}
