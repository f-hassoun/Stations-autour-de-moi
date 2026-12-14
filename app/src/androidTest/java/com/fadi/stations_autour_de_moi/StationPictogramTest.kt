package com.fadi.stations_autour_de_moi

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fadi.stations_autour_de_moi.ui.theme.StationsautourdemoiTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StationPictogramTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun rendersTheOfficialPictogramFromTheBundledCatalog() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val catalog = loadStationCatalog(context)
        val station = catalog.byId.getValue("474151") // Châtelet–Les Halles

        show(StationDetailsUiState(station, catalog.connectionsFor(station), 353.0, false))

        compose.onNodeWithText("RER A").assertExists()
        compose.onNodeWithText("Châtelet").assertExists()
        assertColorVisible(Color(0xFFE3051C)) // Official RER A SVG fill, distinct from the catalog badge.
    }

    @Test
    fun usesTheCatalogColorWhenTheOfficialPictogramIsMissing() {
        val line = StationLine(
            id = "unmapped",
            mode = StationMode.METRO,
            name = "99",
            operators = "RATP",
            backgroundRgb = 0xEAA900,
            foregroundRgb = 0x000000,
        )
        val station = Station("test", "Station test", 48.0, 2.0, null, listOf(line))

        show(StationDetailsUiState(station, emptyList(), null, false))

        compose.onNodeWithText("Métro 99").assertExists()
        assertColorVisible(Color(0xFFEAA900))
    }

    private fun show(state: StationDetailsUiState) {
        compose.setContent {
            StationsautourdemoiTheme(darkTheme = false) {
                StationDetails(
                    uiState = state,
                    onConnectionSelected = {},
                    onBack = {},
                )
            }
        }
    }

    private fun assertColorVisible(color: Color) {
        val pixels = compose.onRoot().captureToImage().toPixelMap()
        val hasColor = (0 until pixels.height step 4).any { y ->
            (0 until pixels.width step 4).any { x -> pixels[x, y] == color }
        }
        assertTrue("Expected the line symbol to contain $color", hasColor)
    }
}
