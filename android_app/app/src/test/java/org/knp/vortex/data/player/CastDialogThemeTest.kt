package org.knp.vortex.data.player

import android.app.Application
import androidx.fragment.app.FragmentActivity
import androidx.mediarouter.app.MediaRouteChooserDialogFragment
import androidx.mediarouter.app.MediaRouteControllerDialog
import androidx.mediarouter.media.MediaControlIntent
import androidx.mediarouter.media.MediaRouteSelector
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.knp.vortex.R
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CastDialogThemeTest {
    @Test
    fun chooserOpensUsingTheActivityTheme() {
        Robolectric.buildActivity(FragmentActivity::class.java).use { controller ->
            controller.get().setTheme(R.style.Theme_MediaServer)
            val activity = controller.setup().get()
            val chooser = MediaRouteChooserDialogFragment().apply {
                routeSelector = MediaRouteSelector.Builder()
                    .addControlCategory(MediaControlIntent.CATEGORY_REMOTE_PLAYBACK)
                    .build()
            }
            // Dialog fragments obtain the host activity's theme, not the Cast button's.
            chooser.showNow(activity.supportFragmentManager, "cast_chooser")
            assertTrue(chooser.requireDialog().isShowing)
            chooser.dismissNow()
        }
    }

    @Test
    fun controllerCanUseTheActivityTheme() {
        Robolectric.buildActivity(FragmentActivity::class.java).use { controller ->
            controller.get().setTheme(R.style.Theme_MediaServer)
            val activity = controller.setup().get()
            assertNotNull(MediaRouteControllerDialog(activity))
        }
    }
}
