package com.medcy1.wateros.launcher

import com.medcy1.wateros.launcher.data.fold
import com.medcy1.wateros.launcher.data.matchApps
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchTest {
    private val apps = listOf("Netflix", "Prime Video", "Disney+", "SmartTube", "Plex", "TV")

    @Test fun foldIgnoresAccentsAndCase() = assertEquals("telerama", fold("  Télérama "))

    @Test fun matchesNameInsideASpokenQuery() =
        assertEquals(listOf("Netflix"), matchApps(apps, { it }, "netflix s'il te plaît"))

    @Test fun matchesPrefixAndWordsFirst() {
        assertEquals(listOf("Prime Video"), matchApps(apps, { it }, "prime"))
        assertEquals(listOf("SmartTube"), matchApps(apps, { it }, "smart"))
    }

    @Test fun shortLabelsDoNotMatchByAccident() =
        assertEquals(emptyList<String>(), matchApps(apps, { it }, "interstellar bande annonce"))

    @Test fun emptyQueryMatchesNothing() = assertEquals(emptyList<String>(), matchApps(apps, { it }, "  "))
}
