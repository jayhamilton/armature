package com.addf.backend.armature.identity;

import java.time.Instant;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.addf.backend.armature.identity.internal.IdentityStore;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;

/**
 * HTTP clients for tests, through the whole application including its security filters, signed in
 * as one of the demo users with a bearer token signed by the application's own issuer key. The
 * token passes the same checks (signature, issuer, audience, expiry) as one from the issuer's
 * token endpoint; {@code SignInFlowTest} shows the endpoints themselves issue such tokens.
 */
public final class SignedInClients {

    public static final String ALICE = "alice@example.com";
    public static final String BOB = "bob@example.com";
    public static final String CAROL = "carol@globex.example";
    public static final String DAVE = "dave@example.com";
    public static final String ERIN = "erin@example.com";

    private final MockMvc mvc;
    private final IdentityStore identities;
    private final NimbusJwtEncoder encoder;
    private final String issuer;

    public SignedInClients(WebApplicationContext context) {
        this.mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        this.identities = context.getBean(IdentityStore.class);
        @SuppressWarnings("unchecked")
        JWKSource<SecurityContext> keys = context.getBean(JWKSource.class);
        this.encoder = new NimbusJwtEncoder(keys);
        this.issuer = context.getEnvironment().getRequiredProperty("armature.identity.issuer");
    }

    public MockMvc mvc() {
        return mvc;
    }

    /** No session, no token. */
    public RestTestClient anonymous() {
        return RestTestClient.bindTo(mvc).build();
    }

    public RestTestClient as(String email) {
        return RestTestClient.bindTo(mvc).defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token(email)).build();
    }

    public String userId(String email) {
        return identities.userByEmail(email).orElseThrow().id();
    }

    /** A token for the demo user with this email, as Armature's issuer would write it. */
    public String token(String email) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(issuer).subject(userId(email))
                .audience(List.of("armature-cli", "armature")).issuedAt(now).expiresAt(now.plusSeconds(300)).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims))
                .getTokenValue();
    }

    /**
     * A token for a peer agent acting for the demo user with this email (SPEC-INC-08, 08b), as Armature's issuer
     * writes one after a token exchange: the person as {@code sub}, the peer as {@code act.sub}, and the scopes it
     * was granted. {@code A2aPeerAgentTest} shows the issuer's token endpoint issuing such tokens.
     */
    public String delegatedToken(String email, String peerClientId, String... scopes) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(issuer).subject(userId(email))
                .audience(List.of(peerClientId, "armature")).issuedAt(now).expiresAt(now.plusSeconds(300))
                .claim("act", java.util.Map.of("sub", peerClientId)).claim("scope", List.of(scopes)).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims))
                .getTokenValue();
    }

    /**
     * What the person does in the browser, signed in to the issuer: open the verification page with
     * the code, then confirm on the consent page which device gets access (unless they already
     * confirmed this client once, when the issuer approves the code straight away).
     */
    public void approveDevice(String userCode, String email) throws Exception {
        MvcResult verification = mvc.perform(get("/oauth2/device_verification?user_code={code}", userCode)
                .with(user(userId(email)))).andReturn();
        String redirect = verification.getResponse().getRedirectedUrl();
        assertThat(redirect).as("the issuer sends the browser on").isNotNull();
        if (redirect.contains("/oauth2/device-signed-in")) {
            return; // Confirmed before in this application context, so the issuer asks for no consent again.
        }
        assertThat(redirect).contains("/oauth2/consent");
        String consentPage = mvc.perform(get(java.net.URI.create(redirect)).with(user(userId(email)))).andReturn()
                .getResponse().getContentAsString();
        Matcher state = Pattern.compile("name=\"state\" value=\"([^\"]+)\"").matcher(consentPage);
        assertThat(state.find()).as(consentPage).isTrue();

        MvcResult approved = mvc.perform(post("/oauth2/device_verification")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("client_id", "armature-cli").param("state", state.group(1)).param("user_code", userCode)
                .param("scope", "profile")
                .with(user(userId(email))).with(csrf())).andReturn();
        assertThat(approved.getResponse().getStatus()).isEqualTo(302);
        assertThat(approved.getResponse().getRedirectedUrl()).endsWith("/oauth2/device-signed-in");
    }
}
