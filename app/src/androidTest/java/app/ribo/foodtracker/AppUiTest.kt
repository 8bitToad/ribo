package app.ribo.foodtracker

import android.content.Context
import android.graphics.Bitmap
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
    private var brand: Long = 0
    private var flavor: Long = 0

    @Before fun seed() { runBlocking {
        db=(ApplicationProvider.getApplicationContext<Context>() as TrackerApplication).db
        root=db.dao().add(NodeEntity(name="QA Energy"))
        brand=db.dao().add(NodeEntity(name="QA Red Bull",parentId=root))
        flavor=db.dao().add(NodeEntity(name="QA Peach",parentId=brand,isProduct=true))
    } }
    @After fun cleanup() { runBlocking {
        db.dao().events().first().forEach { event -> listOf(event.photoPath,event.rearPhotoPath,event.frontPhotoPath).filterNotNull().distinct().forEach { java.io.File(it).delete() } }
        db.dao().nodes().first().filter{it.name.startsWith("QA ")&&it.parentId==null}.forEach{db.dao().delete(it)}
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
        compose.onNodeWithContentDescription("Manage categories").performClick()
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
        compose.onAllNodesWithContentDescription("Take photo").get(compose.onAllNodesWithContentDescription("Take photo").fetchSemanticsNodes().lastIndex).performClick()
        compose.waitUntil(15_000){compose.onAllNodesWithText("Solo").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Solo").assertExists()
        compose.onNodeWithText("Duo").assertExists()
        compose.waitUntil(15_000){compose.onAllNodes(hasContentDescription("Capture photo") and isEnabled()).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithContentDescription("Capture photo").performClick()
        compose.waitUntil(20_000){compose.onAllNodesWithText("Accept").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Accept").performClick()
        compose.waitUntil(10_000){compose.onAllNodesWithText("Save photo").fetchSemanticsNodes().isNotEmpty()}
        compose.onAllNodes(hasText("Save photo") and hasClickAction()).get(compose.onAllNodes(hasText("Save photo") and hasClickAction()).fetchSemanticsNodes().lastIndex).performScrollTo().performClick()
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

    @Test fun centralCameraOpensDirectly() {
        compose.onNodeWithContentDescription("Camera").performClick()
        compose.waitUntil(15_000){compose.onAllNodesWithText("Solo").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Choose an item to photograph").assertDoesNotExist()
    }

    @Test fun settingsTenTapEasterEggShowsHeart() {
        repeat(10){compose.onNodeWithContentDescription("Appearance settings").performClick()}
        compose.waitUntil(5_000){compose.onAllNodesWithContentDescription("Heart").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Close").performClick()
    }

    @Test fun globalGalleryTabShowsAllPhotos() {
        runBlocking { db.dao().addEvent(EventEntity(nodeId=flavor,timestamp=1,photoPath=createTestPhoto("global"))) }
        compose.onNodeWithText("Gallery").performClick()
        compose.waitUntil(5_000){compose.onAllNodes(hasContentDescription("gallery photo",substring=true)).fetchSemanticsNodes().isNotEmpty()}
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
        compose.onAllNodesWithContentDescription("Take photo").get(compose.onAllNodesWithContentDescription("Take photo").fetchSemanticsNodes().lastIndex).performClick()
        compose.waitUntil(15_000){compose.onAllNodesWithContentDescription("Duo camera mode selected").fetchSemanticsNodes().isNotEmpty()}
        compose.mainClock.autoAdvance=false
        compose.mainClock.advanceTimeBy(2000)
        compose.mainClock.autoAdvance=true
        compose.onNodeWithContentDescription("Duo camera mode selected").assertExists()
        compose.onNodeWithContentDescription("Solo camera mode not selected").assertExists()
    }

    @Test fun directCameraCanCreateDestinationAfterCapture() {
        compose.onNodeWithContentDescription("Camera").performClick()
        compose.waitUntil(15_000){compose.onAllNodes(hasContentDescription("Capture photo") and isEnabled()).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithContentDescription("Capture photo").performClick()
        compose.waitUntil(20_000){compose.onAllNodesWithText("Accept").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Accept").performClick()
        compose.onNodeWithText("Create new").performClick()
        compose.onNodeWithText("Name").performTextInput("QA New Product")
        compose.onNodeWithText("Create").performClick()
        compose.waitUntil(5_000){compose.onAllNodesWithText("Save photo").fetchSemanticsNodes().isNotEmpty()}
        compose.onAllNodes(hasText("Save photo") and hasClickAction()).get(compose.onAllNodes(hasText("Save photo") and hasClickAction()).fetchSemanticsNodes().lastIndex).performScrollTo().performClick()
        compose.waitUntil(10_000){runBlocking{db.dao().events().first().isNotEmpty() && db.dao().nodes().first().any{it.name=="QA New Product"}}}
    }

    @Test fun optionalFlavorCanBeAssignedAfterCapture() {
        expandHomeItem()
        compose.onAllNodesWithContentDescription("Take photo").get(1).performClick()
        compose.waitUntil(15_000){compose.onAllNodes(hasContentDescription("Capture photo") and isEnabled()).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithContentDescription("Capture photo").performClick()
        compose.waitUntil(20_000){compose.onAllNodesWithText("Accept").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Accept").performClick()
        compose.waitUntil(10_000){compose.onAllNodesWithText("QA Peach").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("QA Peach").performClick()
        compose.onNode(hasText("Save to QA Peach") and hasClickAction()).performScrollTo().assertIsEnabled().performClick()
        compose.waitUntil(10_000){compose.onAllNodesWithText("Your collection").fetchSemanticsNodes().isNotEmpty()}
        compose.waitUntil(10_000){runBlocking{db.dao().events().first().isNotEmpty()}}
        runBlocking { Assert.assertEquals(flavor,db.dao().events().first().single().nodeId) }
    }

    @Test fun productGalleryIncludesDirectAndFlavorPhotosAndSwipes() {
        val direct=createTestPhoto("direct");val flavored=createTestPhoto("flavor")
        runBlocking { db.dao().addEvent(EventEntity(nodeId=brand,timestamp=1,photoPath=direct));db.dao().addEvent(EventEntity(nodeId=flavor,timestamp=2,photoPath=flavored)) }
        compose.waitUntil(10_000){compose.onAllNodesWithContentDescription("Open gallery").fetchSemanticsNodes().isNotEmpty()}
        compose.onAllNodesWithContentDescription("Open gallery").get(0).performClick()
        compose.waitUntil(10_000){compose.onAllNodes(hasContentDescription("gallery photo",substring=true)).fetchSemanticsNodes().size==2}
        compose.onAllNodes(hasContentDescription("gallery photo",substring=true)).get(0).performClick()
        compose.waitUntil(5_000){compose.onAllNodesWithText("1 / 2").fetchSemanticsNodes().isNotEmpty()}
        compose.onAllNodes(isRoot()).get(1).performTouchInput{swipeLeft()}
        compose.waitUntil(5_000){compose.onAllNodesWithText("2 / 2").fetchSemanticsNodes().isNotEmpty()}
    }

    private fun createTestPhoto(name:String):String {
        val dir=java.io.File(compose.activity.filesDir,"photos").apply{mkdirs()};val file=java.io.File(dir,"qa-$name-${System.currentTimeMillis()}.png")
        Bitmap.createBitmap(8,8,Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG,100,file.outputStream());return file.absolutePath
    }

    @Test fun cameraDuoUsesConcurrentOrSequentialCaptureAndPreservesSources() {
        expandHomeItem()
        compose.onAllNodesWithContentDescription("Take photo").get(compose.onAllNodesWithContentDescription("Take photo").fetchSemanticsNodes().lastIndex).performClick()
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
        compose.waitUntil(10_000){compose.onAllNodesWithText("Save photo").fetchSemanticsNodes().isNotEmpty()}
        compose.onAllNodes(hasText("Save photo") and hasClickAction()).get(compose.onAllNodes(hasText("Save photo") and hasClickAction()).fetchSemanticsNodes().lastIndex).performScrollTo().performClick()
        compose.waitUntil(10_000){runBlocking{db.dao().events().first().isNotEmpty()}}
        runBlocking {
            val event=db.dao().events().first().single()
            Assert.assertTrue(java.io.File(event.photoPath!!).exists())
            Assert.assertTrue(java.io.File(event.rearPhotoPath!!).exists())
            Assert.assertTrue(java.io.File(event.frontPhotoPath!!).exists())
        }
    }
}
