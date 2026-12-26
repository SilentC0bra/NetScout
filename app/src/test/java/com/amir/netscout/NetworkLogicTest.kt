package com.amir.netscout

import com.amir.netscout.feature.devices.LocalSubnet
import com.amir.netscout.feature.firewall.DailyWindow
import com.amir.netscout.feature.firewall.DnsWire
import com.amir.netscout.feature.firewall.DomainRules
import org.junit.Assert.*
import org.junit.Test

class NetworkLogicTest {
    @Test fun localSubnetIsBoundedAndRejectsInvalidOrPublicAddresses() {
        val lan = checkNotNull(LocalSubnet.forScan("192.168.34.9", 16))
        assertEquals(24, lan.prefix)
        assertEquals(254, lan.hostOffsets.count())
        assertEquals(LocalSubnet.parseIp("192.168.34.0"), lan.base)
        assertEquals(6, LocalSubnet.forScan("172.16.4.3", 29)?.hostOffsets?.count())
        assertNull(LocalSubnet.forScan("203.0.113.24", 24))
        assertNull(LocalSubnet.forScan("192.168.300.1", 24))
        assertNull(LocalSubnet.forScan("192.168.1.1", 32))
    }

    @Test fun dailySchedulesHandleMidnightAndBoundaries() {
        val night = DailyWindow(22 * 60, 7 * 60)
        assertTrue(night.contains(22 * 60))
        assertTrue(night.contains(0))
        assertFalse(night.contains(7 * 60))
        assertTrue(DailyWindow(60, 120).contains(60))
        assertFalse(DailyWindow(60, 120).contains(120))
        assertEquals(1439, DailyWindow.minute("23:59"))
        assertNull(DailyWindow.minute("24:00"))
        assertNull(DailyWindow.minute("9:05"))
    }

    @Test fun domainFilterMatchesLabelsNotUnrelatedSuffixes() {
        val rules = DomainRules.parse(" Example.test.\n café.example\n")
        assertTrue(DomainRules.blocks("www.example.test", rules))
        assertTrue(DomainRules.blocks("example.test", rules))
        assertTrue(DomainRules.blocks("café.example", rules))
        assertFalse(DomainRules.blocks("notexample.test", rules))
        assertFalse(DomainRules.blocks("example.test.invalid", rules))
        assertThrows(IllegalArgumentException::class.java) { DomainRules.parse("https://example.test") }
    }

    @Test fun dnsOnlyRepliesToBoundedWellFormedSingleQuestions() {
        val dns = byteArrayOf(3, 9, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0) + byteArrayOf(7) +
            "example".toByteArray() + byteArrayOf(4) + "test".toByteArray() + byteArrayOf(0, 0, 1, 0, 1)
        val q = checkNotNull(DnsWire.question(dns))
        assertEquals("example.test", q.name)
        val r = DnsWire.simpleReply(dns, q.end, 3)
        assertEquals(dns.size, r.size)
        assertEquals(3, r[3].toInt() and 15)
        assertNull(DnsWire.question(dns.copyOf(20)))
        assertNull(DnsWire.question(dns.copyOf().also { it[12] = 0xc0.toByte() }))
        assertNull(DnsWire.question(r))
    }
}
