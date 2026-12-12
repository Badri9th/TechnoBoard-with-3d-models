package com.techno.whiteboard

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.appcompat.view.ContextThemeWrapper
import com.techno.whiteboard.elements.ElementsManager
import com.techno.whiteboard.elements.ExcalidrawRegistryService
import com.techno.whiteboard.elements.SvgIconSearchService
import com.techno.whiteboard.elements.SvgIconSource
import com.techno.whiteboard.elements.SvgRasterizer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnlineAssetsIntegrationTest {

    @After
    fun tearDown() {
        SvgIconSearchService.testTextFetcher = null
        ExcalidrawRegistryService.testTextFetcher = null
    }

    @Test
    fun parseSvgRepoSearchHtmlExtractsDeduplicatedIconsAndDownloadUrls() {
        val html = """
            <a href="/svg/535197/arrow-u-up-left">Arrow</a>
            <a href="https://www.svgrepo.com/svg/535197/arrow-u-up-left">Dup</a>
            <a href="/svg/440517/solar-system">Solar System</a>
        """.trimIndent()

        val icons = SvgIconSearchService.parseSvgRepoSearchHtml(html)
        assertEquals(2, icons.size)
        assertEquals("Arrow U Up Left", icons[0].name)
        assertEquals("https://www.svgrepo.com/show/535197/arrow-u-up-left.svg", icons[0].svgUrl)
        assertEquals("SVG Repo", icons[0].sourceLabel)
        assertEquals("Solar System", icons[1].name)
        assertEquals("https://www.svgrepo.com/show/440517/solar-system.svg", icons[1].svgUrl)
    }

    @Test
    fun parseIconifySearchJsonBuildsApiDownloadUrls() {
        val json = """{"icons":["mdi:microscope","uil:atom"]}"""
        val icons = SvgIconSearchService.parseIconifySearchJson(json)
        assertEquals(2, icons.size)
        assertEquals("Microscope", icons[0].name)
        assertEquals("https://api.iconify.design/mdi/microscope.svg", icons[0].svgUrl)
        assertEquals("Iconify (mdi)", icons[0].sourceLabel)
        assertEquals("Atom", icons[1].name)
        assertEquals("https://api.iconify.design/uil/atom.svg", icons[1].svgUrl)
    }

    @Test
    fun svgIconSearchAutoFallsBackToIconifyWhenSvgRepoEmpty() = runBlocking {
        SvgIconSearchService.testTextFetcher = { url ->
            when {
                url.contains("svgrepo.com") -> "<html><body>No vectors</body></html>"
                url.contains("api.iconify.design/search") -> """{"icons":["mdi:flask-outline"]}"""
                else -> null
            }
        }
        val results = SvgIconSearchService.searchIcons("flask", SvgIconSource.AUTO)
        assertEquals(1, results.size)
        assertEquals("Flask Outline", results[0].name)
        assertEquals("Iconify (mdi)", results[0].sourceLabel)
    }

    @Test
    fun svgRasterizerRendersAndAdaptsMonochromeDarkForDarkCanvasOnly() {
        val sampleSvg = """
            <svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 24 24">
              <path fill="currentColor" d="M4 11h12v2H4z"/>
            </svg>
        """.trimIndent()
        val rendered = SvgRasterizer.renderSvgToBitmap(sampleSvg, targetSizePx = 96)
        assertNotNull(rendered)

        // Monochrome dark icon bitmap -> turns white on Dark Canvas, unchanged on Light Canvas
        val darkBmp = android.graphics.Bitmap.createBitmap(32, 32, android.graphics.Bitmap.Config.ARGB_8888)
        darkBmp.eraseColor(Color.parseColor("#111111"))
        assertTrue(SvgRasterizer.isMonochromeDark(darkBmp))

        val lightCanvasBmp = SvgRasterizer.adaptBitmapForCanvasBackground(darkBmp, isDarkCanvas = false)
        assertEquals(darkBmp, lightCanvasBmp)

        val darkCanvasBmp = SvgRasterizer.adaptBitmapForCanvasBackground(darkBmp, isDarkCanvas = true)
        assertNotEquals(darkBmp, darkCanvasBmp)
        val centerPx = darkCanvasBmp.getPixel(16, 16)
        assertEquals(Color.WHITE, centerPx)

        // Multi-color icon bitmap must NOT be re-tinted to white on dark canvas
        val colorBmp = android.graphics.Bitmap.createBitmap(32, 32, android.graphics.Bitmap.Config.ARGB_8888)
        colorBmp.eraseColor(Color.parseColor("#EF4444"))
        assertFalse(SvgRasterizer.isMonochromeDark(colorBmp))
        val preservedBmp = SvgRasterizer.adaptBitmapForCanvasBackground(colorBmp, isDarkCanvas = true)
        assertEquals(colorBmp, preservedBmp)
    }

    @Test
    fun excalidrawCatalogFiltersAndDownloadsPackIntoElementsManager() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        File(ctx.filesDir, "elements_libraries").deleteRecursively()

        val catalogJson = """
            [
              {
                "id": "pack123",
                "name": "Science Lab Pack",
                "description": "Beakers and atoms for classroom",
                "authors": [{"name": "Jane Teacher"}],
                "source": "jane/science.excalidrawlib",
                "preview": "jane/science.png"
              },
              {
                "id": "pack999",
                "name": "Cloud Architecture",
                "description": "Servers and routers",
                "authors": [{"name": "Dev"}],
                "source": "dev/cloud.excalidrawlib",
                "preview": "dev/cloud.png"
              }
            ]
        """.trimIndent()

        val libJson = """
            {
              "type": "excalidrawlib",
              "version": 2,
              "libraryItems": [
                {
                  "id": "item1",
                  "name": "Beaker",
                  "elements": [
                    {
                      "type": "rectangle",
                      "x": 0,
                      "y": 0,
                      "width": 80,
                      "height": 100,
                      "strokeColor": "#1e1e1e",
                      "backgroundColor": "transparent",
                      "strokeWidth": 2
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        ExcalidrawRegistryService.testTextFetcher = { url ->
            when {
                url.endsWith("libraries.json") -> catalogJson
                url.endsWith("jane/science.excalidrawlib") -> libJson
                else -> null
            }
        }

        val catalog = ExcalidrawRegistryService.fetchCatalog(forceRefresh = true)
        assertEquals(2, catalog.size)

        val filtered = ExcalidrawRegistryService.filterCatalog(catalog, "classroom")
        assertEquals(1, filtered.size)
        val sciencePack = filtered[0]
        assertFalse(ExcalidrawRegistryService.isPackInstalled(ctx, sciencePack))

        val downloaded = ExcalidrawRegistryService.downloadAndOpenPack(ctx, sciencePack)
        assertNotNull(downloaded)
        val (catName, items) = downloaded!!
        assertEquals(1, items.size)
        assertTrue(ExcalidrawRegistryService.isPackInstalled(ctx, sciencePack))

        val imported = ElementsManager.loadImportedLibraries(ctx)
        assertTrue(imported.any { it.category == catName })
    }

    @Test
    fun elementsPopupAndOnlineDrawerLayoutsInflateAllActionsCleanly() {
        val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), androidx.appcompat.R.style.Theme_AppCompat_NoActionBar)
        val inflater = LayoutInflater.from(ctx)

        val picker = inflater.inflate(R.layout.popup_elements_picker, null, false)
        assertNotNull(picker.findViewById<View>(R.id.opt3DModels))
        assertNotNull(picker.findViewById<View>(R.id.optSvgIcons))
        assertNotNull(picker.findViewById<View>(R.id.optIconsLibraries))

        val elementsDialog = inflater.inflate(R.layout.dialog_elements, null, false)
        assertNotNull(elementsDialog.findViewById<TextView>(R.id.btnOnlineExcalidrawPacks))

        val onlineDrawer = inflater.inflate(R.layout.dialog_online_assets, null, false)
        assertNotNull(onlineDrawer.findViewById<View>(R.id.btnModeSvg))
        assertNotNull(onlineDrawer.findViewById<View>(R.id.btnModeExcalidraw))
        assertNotNull(onlineDrawer.findViewById<View>(R.id.etAssetSearch))
        assertNotNull(onlineDrawer.findViewById<View>(R.id.rvAssetResults))
    }
}
