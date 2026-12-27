package com.addf.backend.armature.datasource;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** What an organization's administrator may never approve (SPEC-INC-14, 14c). Addresses only, so no name is looked up. */
class PublicAddressesTest {

    private final PublicAddresses addresses = new PublicAddresses();

    @ParameterizedTest
    @ValueSource(strings = { "127.0.0.1", "127.1", "2130706433", "0.0.0.0", "10.1.2.3", "172.16.0.1", "172.31.255.255",
            "192.168.1.1", "169.254.169.254", "100.64.0.1", "192.0.0.8", "198.18.0.1", "224.0.0.1", "240.0.0.1",
            "255.255.255.255", "[::1]", "[::]", "[fe80::1]", "[fd00:ec2::254]", "[ff02::1]", "[::ffff:10.0.0.1]",
            "[64:ff9b::a00:1]", "[2002:a00:1::1]", "[2001:0:a00:1::1]" })
    void anAddressInsideANetworkIsNotPublic(String host) {
        assertThat(addresses.isPublic(host)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = { "8.8.8.8", "172.32.0.1", "192.0.1.1", "100.128.0.1", "[2606:4700:4700::1111]" })
    void anAddressOnTheInternetIs(String host) {
        assertThat(addresses.isPublic(host)).isTrue();
    }
}
