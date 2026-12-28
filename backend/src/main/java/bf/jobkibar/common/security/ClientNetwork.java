package bf.jobkibar.common.security;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.HexFormat;

/** Réseau d'où vient une requête, pour limiter le nombre d'essais. */
public final class ClientNetwork {

    private static final int IPV6_NETWORK_BYTES = 8;

    private ClientNetwork() {
    }

    /** Un abonné IPv6 dispose d'un réseau /64 entier : compter par adresse serait sans effet. */
    public static String of(String address) {
        if (!address.contains(":")) {
            return address;
        }
        try {
            byte[] bytes = InetAddress.getByName(address).getAddress();
            return bytes.length > IPV6_NETWORK_BYTES
                    ? HexFormat.of().formatHex(Arrays.copyOf(bytes, IPV6_NETWORK_BYTES)) + "/64"
                    : address;
        } catch (UnknownHostException ex) {
            return address;
        }
    }
}
