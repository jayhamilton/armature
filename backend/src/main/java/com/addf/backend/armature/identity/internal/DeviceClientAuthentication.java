package com.addf.backend.armature.identity.internal;

import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.web.authentication.AuthenticationConverter;

/**
 * Lets a public client (no secret, such as {@code armature-cli} in a terminal) use the device
 * authorization grant. Spring Security authenticates a public client only through PKCE, which the
 * device flow has no place for; RFC 8628 identifies such a client by its {@code client_id} alone.
 * This follows the device grant sample from the Spring Authorization Server project.
 */
final class DeviceClientAuthentication {

    private static final String DEVICE_CODE = AuthorizationGrantType.DEVICE_CODE.getValue();

    private DeviceClientAuthentication() {
    }

    /** A public client identified for the device flow; kept apart from PKCE's public client token. */
    static final class Token extends OAuth2ClientAuthenticationToken {

        Token(String clientId) {
            super(clientId, ClientAuthenticationMethod.NONE, null, Map.of());
        }

        Token(RegisteredClient client) {
            super(client, ClientAuthenticationMethod.NONE, null);
        }
    }

    /** Reads {@code client_id} from a device authorization request, or a token request for a device code. */
    static AuthenticationConverter converter(String deviceAuthorizationPath, String tokenPath) {
        return (HttpServletRequest request) -> {
            String path = request.getRequestURI().substring(request.getContextPath().length());
            boolean deviceRequest = path.equals(deviceAuthorizationPath)
                    || (path.equals(tokenPath) && DEVICE_CODE.equals(request.getParameter(OAuth2ParameterNames.GRANT_TYPE)));
            String clientId = request.getParameter(OAuth2ParameterNames.CLIENT_ID);
            if (!deviceRequest || clientId == null || request.getParameter(OAuth2ParameterNames.CLIENT_SECRET) != null) {
                return null;
            }
            return new Token(clientId);
        };
    }

    /** Accepts the client when it is registered and allowed to authenticate with no secret. */
    static AuthenticationProvider provider(RegisteredClientRepository clients) {
        return new AuthenticationProvider() {

            @Override
            public Authentication authenticate(Authentication authentication) {
                RegisteredClient client = clients.findByClientId(((Token) authentication).getPrincipal().toString());
                if (client == null || !client.getClientAuthenticationMethods().contains(ClientAuthenticationMethod.NONE)) {
                    throw new OAuth2AuthenticationException(OAuth2ErrorCodes.INVALID_CLIENT);
                }
                return new Token(client);
            }

            @Override
            public boolean supports(Class<?> authentication) {
                return Token.class.isAssignableFrom(authentication);
            }
        };
    }
}
