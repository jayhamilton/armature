package com.addf.backend.armature.datasource.internal;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import com.addf.backend.armature.datasource.DataSourceUnavailableException;
import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Encrypts the credentials kept in the database (SPEC-INC-14, 14c), with AES-256-GCM and a key that is not in the
 * database: {@code armature.datasource.credential-key}, 32 bytes in Base64. The endpoint's id is authenticated along
 * with the credential, so one cannot be moved to another endpoint's row.
 *
 * <p>Without a key the application starts, and everything but saving a credential works.
 */
@Component
@Profile("postgres")
class CredentialCipher {

    private static final String PROPERTY = "armature.datasource.credential-key";
    /** Says how the rest was made, so that another way can be added. */
    private static final String VERSION = "v1:";
    private static final int KEY_BYTES = 32;
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKey key;
    private final SecureRandom random = new SecureRandom();

    CredentialCipher(@Value("${" + PROPERTY + ":}") String key) {
        this.key = key.isBlank() ? null : new SecretKeySpec(bytes(key.strip()), "AES");
    }

    /** @throws InvalidRequestException when there is no key: a credential is never kept as it is */
    String encrypt(String credential, String endpointId) {
        if (key == null) {
            throw new InvalidRequestException(List.of(new FieldProblem("/credentialValue", "this installation cannot keep "
                    + "keys or passwords yet. Whoever runs Armature sets ARMATURE_DATASOURCE_CREDENTIAL_KEY first.")));
        }
        byte[] nonce = new byte[NONCE_BYTES];
        random.nextBytes(nonce);
        try {
            byte[] encrypted = cipher(Cipher.ENCRYPT_MODE, nonce, endpointId)
                    .doFinal(credential.getBytes(StandardCharsets.UTF_8));
            byte[] both = Arrays.copyOf(nonce, NONCE_BYTES + encrypted.length);
            System.arraycopy(encrypted, 0, both, NONCE_BYTES, encrypted.length);
            return VERSION + Base64.getEncoder().encodeToString(both);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("AES-256-GCM is not available", e);
        }
    }

    /** @throws DataSourceUnavailableException when this installation's key is not the one it was encrypted with */
    String decrypt(String encrypted, String endpointId) {
        if (key != null && encrypted.startsWith(VERSION)) {
            try {
                byte[] both = Base64.getDecoder().decode(encrypted.substring(VERSION.length()));
                byte[] nonce = Arrays.copyOf(both, NONCE_BYTES);
                return new String(cipher(Cipher.DECRYPT_MODE, nonce, endpointId)
                        .doFinal(both, NONCE_BYTES, both.length - NONCE_BYTES), StandardCharsets.UTF_8);
            } catch (GeneralSecurityException | IllegalArgumentException wrongKeyOrDamaged) {
                // Said below: which of the two it is makes no difference to what helps.
            }
        }
        throw new DataSourceUnavailableException("The endpoint's saved key or password cannot be read, because "
                + "ARMATURE_DATASOURCE_CREDENTIAL_KEY is missing or has changed. Enter it again under Settings, Endpoints.");
    }

    private Cipher cipher(int mode, byte[] nonce, String endpointId) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, nonce));
        cipher.updateAAD(endpointId.getBytes(StandardCharsets.UTF_8));
        return cipher;
    }

    private static byte[] bytes(String key) {
        try {
            byte[] bytes = Base64.getDecoder().decode(key);
            if (bytes.length == KEY_BYTES) {
                return bytes;
            }
        } catch (IllegalArgumentException notBase64) {
            // Said below, without the value.
        }
        throw new IllegalStateException(PROPERTY + " has to be " + KEY_BYTES + " bytes in Base64, as 'openssl rand "
                + "-base64 32' prints them.");
    }
}
