package id.elvano.billing.core.network

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class LocalSubnetValidatorTest {
    @Test fun acceptsPrivateIpv4AndLoopback() {
        listOf("10.0.0.1", "172.16.0.1", "172.31.255.254", "192.168.1.2", "127.0.0.1").forEach {
            assertTrue(it, LocalSubnetValidator.isAllowed(it))
        }
    }

    @Test fun rejectsPublicAndLinkLocalIpv4() {
        listOf("8.8.8.8", "172.32.0.1", "192.167.1.1", "169.254.1.1", "127.0.0.2").forEach {
            assertFalse(it, LocalSubnetValidator.isAllowed(it))
        }
    }

    @Test fun acceptsUniqueLocalAndIpv6Loopback() {
        assertTrue(LocalSubnetValidator.isAllowed(InetAddress.getByName("fc00::1")))
        assertTrue(LocalSubnetValidator.isAllowed(InetAddress.getByName("::1")))
    }

    @Test fun rejectsHostnamesWithoutDnsResolution() {
        assertFalse(LocalSubnetValidator.isAllowed("localhost"))
        assertFalse(LocalSubnetValidator.isAllowed("example.com"))
    }
}
