package com.medcy1.wateros.launcher

import com.medcy1.wateros.launcher.data.dnsName
import com.medcy1.wateros.launcher.data.relativeTime
import com.medcy1.wateros.launcher.ui.moved
import org.junit.Assert.assertEquals
import org.junit.Test

class LogicTest {
    @Test fun moveClampsAndReorders() {
        val l = listOf("a", "b", "c", "d", "e")
        assertEquals(listOf("b", "a", "c", "d", "e"), moved(l, "a", 1))
        assertEquals(listOf("a", "b", "c", "e", "d"), moved(l, "d", 5))   // clamped to end
        assertEquals(listOf("c", "a", "b", "d", "e"), moved(l, "c", -3))  // clamped to start
        assertEquals(l, moved(l, "zz", 1))                               // unknown package: unchanged
    }

    @Test fun dnsNamesWaterStickResolvers() {
        assertEquals("AdGuard", dnsName("dns.adguard-dns.com"))
        assertEquals("Quad9", dnsName("dns.quad9.net"))
        assertEquals("Cloudflare", dnsName("one.one.one.one"))
        assertEquals("dns.example.org", dnsName("dns.example.org"))
    }

    @Test fun fastAnimatorBlocksOnlyAnEnabledAmazonMenu() {
        assertEquals(true, amazonMenuBlocked(stockEnabled = true, animatorScale = 0.5f))
        assertEquals(false, amazonMenuBlocked(stockEnabled = true, animatorScale = 1f))
        assertEquals(false, amazonMenuBlocked(stockEnabled = false, animatorScale = 0.5f))
    }

    @Test fun relativeTimeBuckets() {
        val now = 10L * 86_400_000
        assertEquals("Ouverte à l'instant", relativeTime(now - 20_000, now))
        assertEquals("Ouverte il y a 5 min", relativeTime(now - 5 * 60_000, now))
        assertEquals("Ouverte il y a 2 h", relativeTime(now - 2 * 3_600_000, now))
        assertEquals("Ouverte il y a 3 j", relativeTime(now - 3 * 86_400_000L, now))
    }
}
