package com.addf.backend.armature.datasource.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;

import com.addf.backend.armature.datasource.DataSourceUnavailableException;
import com.addf.backend.armature.problem.InvalidRequestException;
import org.junit.jupiter.api.Test;

/** Credentials are encrypted before they reach the database (SPEC-INC-14, 14c). */
class CredentialCipherTest {

    private final CredentialCipher cipher = new CredentialCipher(key((byte) 1));

    @Test
    void aCredentialReadsBackAndIsNeverWrittenTheSameTwice() {
        String encrypted = cipher.encrypt("s3cret é", "one");
        assertThat(encrypted).startsWith("v1:").doesNotContain("s3cret").isNotEqualTo(cipher.encrypt("s3cret é", "one"));
        assertThat(cipher.decrypt(encrypted, "one")).isEqualTo("s3cret é");
    }

    @Test
    void anotherEndpointAnotherKeyOrAChangeCannotReadIt() {
        String encrypted = cipher.encrypt("s3cret", "one");
        assertThatThrownBy(() -> cipher.decrypt(encrypted, "two")).isInstanceOf(DataSourceUnavailableException.class);
        assertThatThrownBy(() -> new CredentialCipher(key((byte) 2)).decrypt(encrypted, "one"))
                .isInstanceOf(DataSourceUnavailableException.class);
        assertThatThrownBy(() -> new CredentialCipher("").decrypt(encrypted, "one"))
                .isInstanceOf(DataSourceUnavailableException.class);
        assertThatThrownBy(() -> cipher.decrypt("v1:AAAA", "one")).isInstanceOf(DataSourceUnavailableException.class);
        assertThatThrownBy(() -> cipher.decrypt("s3cret", "one")).isInstanceOf(DataSourceUnavailableException.class);
    }

    @Test
    void withoutAKeyNoneIsKept() {
        assertThatThrownBy(() -> new CredentialCipher(" ").encrypt("s3cret", "one"))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("ARMATURE_DATASOURCE_CREDENTIAL_KEY");
    }

    @Test
    void aKeyOfTheWrongLengthStopsTheApplicationWithoutSayingIt() {
        for (String wrong : new String[] { "not base64!", Base64.getEncoder().encodeToString(new byte[16]) }) {
            assertThatThrownBy(() -> new CredentialCipher(wrong)).isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("openssl rand").hasMessageNotContaining(wrong);
        }
    }

    private static String key(byte value) {
        byte[] bytes = new byte[32];
        java.util.Arrays.fill(bytes, value);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
