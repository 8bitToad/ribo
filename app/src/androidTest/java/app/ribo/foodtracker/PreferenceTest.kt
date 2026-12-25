package app.ribo.foodtracker

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PreferenceTest {
    @Test fun cameraAndAppearanceSettingsSurviveStoreRecreation() { runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val camera=CameraStore(context);camera.save(CameraPrefs("Duo",true,5,0))
        val appearance=AppearanceStore(context);appearance.save(presets.getValue("Cherry").copy(radius=28f,gradient=true))
        val restoredCamera=CameraStore(context).flow.first();val restoredAppearance=AppearanceStore(context).flow.first()
        assertEquals(CameraPrefs("Duo",true,5,0),restoredCamera)
        assertEquals("Cherry",restoredAppearance.preset);assertEquals(28f,restoredAppearance.radius)
        camera.save(CameraPrefs())
        appearance.save(AppearancePrefs())
    } }
}
