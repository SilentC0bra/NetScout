package com.amir.netscout

import com.amir.netscout.feature.baseline.EncryptedBaseline
import com.amir.netscout.feature.firewall.DailyWindow
import com.amir.netscout.feature.firewall.WeeklyWindows
import com.amir.netscout.feature.share.QrLink
import java.time.DayOfWeek.*
import org.junit.Assert.*
import org.junit.Test

class NetScout43Test {
    @Test fun samePrivateIpOnDifferentWifiDoesNotShareTrust() {
        val home = requireNotNull(networkIdentity("Home | Wi-Fi", "192.168.1.1"))
        val guest = requireNotNull(networkIdentity("Guest Wi-Fi", "192.168.1.1"))
        assertNotEquals(scopedDeviceKey(home, "192.168.1.42"), scopedDeviceKey(guest, "192.168.1.42"))
        assertNotEquals(scopedDeviceKey(home, "192.168.1.42"), scopedDeviceKey(null, "192.168.1.42"))
        assertNull(networkIdentity("—", "192.168.1.1"))
        assertEquals(scopedDeviceKey(home, "AA:BB:CC:DD:EE:FF"), scopedDeviceKey(home, "aa:bb:cc:dd:ee:ff"))
    }

    @Test fun weeklyWindowsHonorAnOvernightBoundaryAndWeekendRules() {
        val rules = WeeklyWindows(mapOf(FRIDAY to DailyWindow(1320, 360), SUNDAY to DailyWindow(480, 600)))
        assertFalse(rules.contains(FRIDAY, 300))
        assertTrue(rules.contains(FRIDAY, 1320))
        assertTrue(rules.contains(SATURDAY, 359))
        assertFalse(rules.contains(SATURDAY, 360))
        assertTrue(rules.contains(SUNDAY, 480))
        assertFalse(rules.contains(SUNDAY, 600))
        assertTrue(WeeklyWindows(mapOf(SUNDAY to DailyWindow(1320, 360))).contains(MONDAY, 0))
    }

    @Test fun encryptedBackupRoundTripAndWrongPasswordDoNotReturnPlaintext() {
        val secret = "long test password".toCharArray()
        val plain = "trusted devices fixture".toByteArray()
        val encrypted = EncryptedBaseline.encrypt(plain, secret)
        assertArrayEquals(plain, EncryptedBaseline.decrypt(encrypted.inputStream(), secret))
        assertThrows(java.security.GeneralSecurityException::class.java) {
            EncryptedBaseline.decrypt(encrypted.inputStream(), "wrong passphrase".toCharArray())
        }
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedBaseline.decrypt(byteArrayOf(0).inputStream(), secret)
        }
    }

    @Test fun qrOnlyParsesExplicitlySupportedTransferFormat() {
        val qr = QrLink("192.168.1.10", 55001, "a".repeat(48), "1".repeat(64))
        assertEquals(qr, QrLink.parse(qr.encode()))
        assertNull(QrLink.parse("https://example.com/"))
        assertNull(QrLink.parse(qr.copy(host = "999.168.1.10").encode()))
        assertNull(QrLink.parse(qr.copy(port = 80).encode()))
        assertNull(QrLink.parse(qr.encode() + "\n"))
    }
}
