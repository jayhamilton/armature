package com.addf.backend.armature.datasource;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;

import org.springframework.stereotype.Component;

/**
 * Whether a host is on the public internet (SPEC-INC-14, 14c). An administrator of an organization may approve only
 * such a host: the server stands inside its operator's network, so a private address would let that administrator
 * read services meant for nobody outside it, such as a cloud's metadata service.
 */
@Component
public class PublicAddresses {

    /** Whether the host is known and every address it has is public. */
    boolean isPublic(String host) {
        List<InetAddress> addresses = lookUp(host);
        return !addresses.isEmpty() && addresses.stream().allMatch(PublicAddresses::isPublic);
    }

    /** Whether any address of the host is link local, where clouds answer for the machine itself. */
    boolean isLinkLocal(String host) {
        return lookUp(host).stream().anyMatch(InetAddress::isLinkLocalAddress);
    }

    /** The host's addresses, or none when it is not known. Java keeps an answer for some seconds, so the connection uses it too. */
    protected List<InetAddress> lookUp(String host) {
        try {
            return List.of(InetAddress.getAllByName(host));
        } catch (UnknownHostException e) {
            return List.of();
        }
    }

    static boolean isPublic(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) {
            return false;
        }
        byte[] bytes = address.getAddress();
        int first = bytes[0] & 0xff;
        int second = bytes[1] & 0xff;
        if (address instanceof Inet4Address) {
            return first != 0 && first < 240                                       // this network, reserved
                    && !(first == 100 && second >= 64 && second <= 127)            // carrier grade NAT
                    && !(first == 192 && second == 0 && (bytes[2] & 0xff) == 0)    // protocol assignments
                    && !(first == 198 && (second == 18 || second == 19));          // benchmarking
        }
        // Only global unicast, 2000::/3; and not 6to4 or Teredo (2002::/16, 2001::/32), which carry an IPv4 address.
        boolean carriesIpv4 = first == 0x20 && second == 0x02
                || first == 0x20 && second == 0x01 && bytes[2] == 0 && bytes[3] == 0;
        return (first & 0xe0) == 0x20 && !carriesIpv4;
    }
}
