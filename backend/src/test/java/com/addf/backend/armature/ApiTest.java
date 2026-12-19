package com.addf.backend.armature;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.context.WebApplicationContext;

import com.addf.backend.armature.identity.SignedInClients;

/**
 * Base for tests that call the HTTP API through the whole application (MockMvc underneath, no
 * port). Every subclass shares one application context, so tests must not assume an empty
 * repository: each creates what it reads, and filters by what it created. {@link #client} is signed
 * in as Alice with a bearer token from the application's own issuer (INC-01c).
 */
@SpringBootTest(properties = "spring.ai.ollama.init.pull-model-strategy=never")
public abstract class ApiTest {

    @Autowired
    private WebApplicationContext context;

    /** Signed in as Alice, of the Default organization. */
    protected RestTestClient client;

    /** Clients for other demo users, and for nobody at all. */
    protected SignedInClients signedIn;

    @BeforeEach
    void bindClient() {
        signedIn = new SignedInClients(context);
        client = signedIn.as(SignedInClients.ALICE);
    }
}
