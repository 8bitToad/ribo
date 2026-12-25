package app.ribo.foodtracker

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val cameraPermission: GrantPermissionRule = GrantPermissionRule.grant(android.Manifest.permission.CAMERA)
    private lateinit var db: TrackerDatabase
    private var root: Long = 0

    @Before fun seed() { runBlocking {
        db=(ApplicationProvider.getApplicationContext<Context>() as TrackerApplication).db
        root=db.dao().add(NodeEntity(name="QA Energy"))
        val brand=db.dao().add(NodeEntity(name="QA Red Bull",parentId=root))
        db.dao().add(NodeEntity(name="QA Peach",parentId=brand,isProduct=true))
    } }
    @After fun cleanup() { runBlocking {
        db.dao().events().first().forEach { event -> listOf(event.photoPath,event.rearPhotoPath,event.frontPhotoPath).filterNotNull().distinct().forEach { java.io.File(it).delete() } }
        db.dao().node(root)?.let{db.dao().delete(it)}
        (compose.activity.applicationContext as TrackerApplication).cameraStore.save(CameraPrefs())
        (compose.activity.applicationContext as TrackerApplication).appearanceStore.save(AppearancePrefs())
    } }

    private fun expandHomeItem(){
        compose.waitUntil(10_000){compose.onAllNodesWithContentDescription("Expand QA Energy").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithContentDescription("Expand QA Energy").performClick()
        compose.waitUntil(5_000){compose.onAllNodesWithContentDescription("Expand QA Red Bull").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithContentDescription("Expand QA Red Bull").performClick()
        compose.waitUntil(5_000){compose.onAllNodesWithText("QA Peach").fetchSemanticsNodes().isNotEmpty()}
    }

    @Test fun navigationTreeIncrementAndStatsStayIntegrated() {
        expandHomeItem()
        compose.onNodeWithText("Categories").performClick()
        compose.onNodeWithContentDescription("Expand QA Energy").performClick()
        compose.waitUntil(5_000){compose.onAllNodesWithContentDescription("Expand QA Red Bull").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithContentDescription("Expand QA Red Bull").performClick()
        compose.onNodeWithText("QA Peach").assertExists()
        compose.onNodeWithText("Home").performClick()
        expandHomeItem()
        compose.onNodeWithText("+1").performClick()
        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("QA Peach").assertExists()
        compose.onNodeWithText("Statistics").performClick()
        compose.onNodeWithText("QA Energy").assertExists()
        runBlocking { Assert.assertEquals(1,db.dao().events().first().size) }
    }

    @Test fun cameraOpensAndCompletesSoloCapture() {
        expandHomeItem()
        compose.onNodeWithContentDescription("Take photo").performClick()
        compose.waitUntil(15_000){compose.onAllNodesWithText("Solo").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Solo").assertExists()
        compose.onNodeWithText("Duo").assertExists()
        compose.waitUntil(15_000){compose.onAllNodes(hasContentDescription("Capture photo") and isEnabled()).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithContentDescription("Capture photo").performClick()
        compose.waitUntil(20_000){compose.onAllNodesWithText("Accept").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Accept").performClick()
        compose.waitUntil(10_000){compose.onAllNodesWithText("QA Peach").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Statistics").performClick()
        compose.waitUntil(10_000){compose.onAllNodes(hasContentDescription("photo",substring=true)).fetchSemanticsNodes().isNotEmpty()}
        compose.onAllNodes(hasContentDescription("photo",substring=true)).get(0).performClick()
        compose.onNodeWithText("QA Peach").assertExists()
        compose.onNodeWithText("Close").performClick()
        compose.activityRule.scenario.recreate()
        compose.waitUntil(10_000){compose.onAllNodesWithText("QA Energy").fetchSemanticsNodes().isNotEmpty()}
        runBlocking { val event=db.dao().events().first().single();Assert.assertNotNull(event.photoPath);Assert.assertTrue(java.io.File(event.photoPath!!).exists()) }
    }

    @Test fun centralCameraPickerIsAvailableFromHome() {
        compose.onNodeWithContentDescription("Camera").performClick()
        compose.waitUntil(5_000){compose.onAllNodesWithText("Choose an item to photograph").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("QA Peach").performClick()
        compose.waitUntil(15_000){compose.onAllNodesWithText("Solo").fetchSemanticsNodes().isNotEmpty()}
    }

    @Test fun allPresetThemesApplyGloballyAndPersist() {
        compose.onNodeWithContentDescription("Appearance settings").performClick()
        presets.keys.forEach { name -> compose.onNodeWithText(name).performScrollTo().performClick();compose.onNodeWithText("LIVE PREVIEW").performScrollTo(); }
        compose.onNodeWithText("Cherry").performScrollTo().performClick()
        compose.onNodeWithText("Apply").performScrollTo().performClick()
        compose.waitUntil(10_000){runBlocking{AppearanceStore(compose.activity.applicationContext).flow.first().preset=="Cherry"}}
    }

    @Test fun cameraModeRestoresWithoutToggling() {
        runBlocking { (compose.activity.applicationContext as TrackerApplication).cameraStore.save(CameraPrefs(mode="Duo")) }
        expandHomeItem()
        compose.onNodeWithContentDescription("Take photo").performClick()
        compose.waitUntil(15_000){compose.onAllNodesWithContentDescription("Duo camera mode selected").fetchSemanticsNodes().isNotEmpty()}
        compose.mainClock.autoAdvance=false
        compose.mainClock.advanceTimeBy(2000)
        compose.mainClock.autoAdvance=true
        compose.onNodeWithContentDescription("Duo camera mode selected").assertExists()
        compose.onNodeWithContentDescription("Solo camera mode not selected").assertExists()
    }

    @Test fun cameraDuoUsesConcurrentOrSequentialCaptureAndPreservesSources() {
        expandHomeItem()
        compose.onNodeWithContentDescription("Take photo").performClick()
        compose.onNodeWithText("Duo").performClick()
        compose.waitUntil(15_000){compose.onAllNodes(hasContentDescription("Capture photo") and isEnabled()).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithContentDescription("Capture photo").performClick()
        compose.waitUntil(20_000){
            compose.onAllNodesWithText("Now take the front-camera photo").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodes(hasText("Simultaneous Duo was unavailable",substring=true)).fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Accept").fetchSemanticsNodes().isNotEmpty()
        }
        if(compose.onAllNodes(hasText("Simultaneous Duo was unavailable",substring=true)).fetchSemanticsNodes().isNotEmpty()) {
            compose.waitUntil(15_000){compose.onAllNodes(hasContentDescription("Capture photo") and isEnabled()).fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithContentDescription("Capture photo").performClick()
            compose.waitUntil(20_000){compose.onAllNodesWithText("Now take the front-camera photo").fetchSemanticsNodes().isNotEmpty()}
        }
        if(compose.onAllNodesWithText("Now take the front-camera photo").fetchSemanticsNodes().isNotEmpty()) {
            compose.waitUntil(15_000){compose.onAllNodes(hasContentDescription("Capture photo") and isEnabled()).fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithContentDescription("Capture photo").performClick()
        }
        compose.waitUntil(20_000){compose.onAllNodesWithText("Accept").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Accept").performClick()
        compose.waitUntil(10_000){runBlocking{db.dao().events().first().isNotEmpty()}}
        runBlocking {
            val event=db.dao().events().first().single()
            Assert.assertTrue(java.io.File(event.photoPath!!).exists())
            Assert.assertTrue(java.io.File(event.rearPhotoPath!!).exists())
            Assert.assertTrue(java.io.File(event.frontPhotoPath!!).exists())
        }
    }
}
