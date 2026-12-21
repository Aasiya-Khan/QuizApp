package com.quizapp.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// S10: the address shown on the host screen for phones.
class HostServerTest {

    @Test
    void phoneUrlIsTheServerAddressWithThePort() {
        assertEquals("http://10.69.126.103:8080", HostServer.phoneUrl("10.69.126.103"));
    }

    @Test
    void addressesLeaveOutNoNetworkAddresses() {
        assertTrue(HostServer.addresses().stream().noneMatch(ip -> ip.startsWith("169.254.") || ip.equals("127.0.0.1")));
    }
}
