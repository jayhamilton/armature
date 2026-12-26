package com.addf.backend.armature.a2a;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Links in artifacts are absolute: a peer agent has no base address to resolve Armature's hrefs against. The base
 * is the address peers reach this backend at, the same one its issuer and agent card name.
 */
@Component
class A2aLinks {

    private final String base;

    A2aLinks(@Value("${armature.identity.issuer}") String issuer) {
        this.base = issuer.endsWith("/") ? issuer.substring(0, issuer.length() - 1) : issuer;
    }

    String absolute(String href) {
        if (href == null || href.startsWith("http://") || href.startsWith("https://")) {
            return href;
        }
        return base + (href.startsWith("/") ? href : "/" + href);
    }

    /**
     * A HAL {@code _links} object as relation to absolute href, without the CURIE; {@code self} is kept, since a
     * peer has no other way to find the resource again.
     */
    Map<String, String> hrefs(Map<String, Object> links) {
        Map<String, String> hrefs = new LinkedHashMap<>();
        links.forEach((relation, link) -> {
            if (link instanceof Map<?, ?> map && map.get("href") != null) {
                hrefs.put(relation, absolute(String.valueOf(map.get("href"))));
            }
        });
        return hrefs;
    }

    /** The agent's JSON-RPC address, as the agent card gives it. */
    String endpoint() {
        return base + A2aController.PATH;
    }
}
