package com.addf.backend.armature.datasource;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Signs and checks webhook calls the <a href="https://www.standardwebhooks.com/">Standard Webhooks</a> way
 * (SPEC-INC-09, decision 3), for calls into Armature from a capability's hub and for Armature's own hub's
 * deliveries. A call carries three headers: {@code webhook-id} (the message's id), {@code webhook-timestamp}
 * (seconds since the epoch), and {@code webhook-signature} ({@code v1,} and the Base64 HMAC-SHA256 of
 * {@code id.timestamp.body} under the secret). A secret is {@code whsec_} and Base64 of 24 random bytes.
 *
 * <p>Plain JDK code, so a subscriber can check Armature's signatures with any Standard Webhooks library and a
 * service can be checked without one.
 */
public final class WebhookSignature {

    public static final String ID = "webhook-id";
    public static final String TIMESTAMP = "webhook-timestamp";
    public static final String SIGNATURE = "webhook-signature";

    /** How far a call's timestamp may be from now, either way, before it is refused as replayed. */
    public static final Duration TOLERANCE = Duration.ofMinutes(5);

    private static final String PREFIX = "whsec_";
    private static final SecureRandom RANDOM = new SecureRandom();

    private WebhookSignature() {
    }

    /** A new random secret, {@code whsec_} and Base64. */
    public static String newSecret() {
        byte[] key = new byte[24];
        RANDOM.nextBytes(key);
        return PREFIX + Base64.getEncoder().encodeToString(key);
    }

    /** The three headers that sign {@code body} as message {@code id}, sent {@code at}. */
    public static Map<String, String> headers(String secret, String id, Instant at, String body) {
        String timestamp = Long.toString(at.getEpochSecond());
        return Map.of(ID, id, TIMESTAMP, timestamp, SIGNATURE, "v1," + sign(secret, id, timestamp, body));
    }

    /**
     * Whether the headers sign {@code body} with {@code secret} and the timestamp is within {@link #TOLERANCE} of
     * {@code now}. The signature header may hold several space separated signatures (a secret being rotated); one
     * that matches is enough. Compared in constant time.
     */
    public static boolean verifies(String secret, String id, String timestamp, String signatures, String body,
            Instant now) {
        if (secret == null || id == null || timestamp == null || signatures == null || body == null) {
            return false;
        }
        long seconds;
        try {
            seconds = Long.parseLong(timestamp.trim());
        } catch (NumberFormatException notANumber) {
            return false;
        }
        if (Duration.between(Instant.ofEpochSecond(seconds), now).abs().compareTo(TOLERANCE) > 0) {
            return false;
        }
        byte[] expected = sign(secret, id, timestamp.trim(), body).getBytes(StandardCharsets.US_ASCII);
        for (String signature : signatures.trim().split(" +")) {
            if (signature.startsWith("v1,") && MessageDigest.isEqual(expected,
                    signature.substring(3).getBytes(StandardCharsets.US_ASCII))) {
                return true;
            }
        }
        return false;
    }

    private static String sign(String secret, String id, String timestamp, String body) {
        byte[] key = Base64.getDecoder().decode(secret.startsWith(PREFIX) ? secret.substring(PREFIX.length()) : secret);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            byte[] digest = mac.doFinal((id + "." + timestamp + "." + body).getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 is not available", e);
        }
    }
}
