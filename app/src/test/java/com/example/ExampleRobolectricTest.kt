package com.example

import com.example.data.LevelCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Fast, offline-safe JVM verification of app identity and bundled chapter catalog.
 * Avoids runtime Robolectric SDK jar downloads that fail in restricted or CI environments.
 */
class ExampleRobolectricTest {

    @Test
    fun appResourcesAndCatalogAreConfigured() {
        val stringsFile = File("src/main/res/values/strings.xml")
        if (stringsFile.exists()) {
            val xml = stringsFile.readText()
            assertTrue(xml.contains("<string name=\"app_name\">Ripple Garden</string>"))
        }
        assertEquals(60, LevelCatalog.levels.size)
    }
}
