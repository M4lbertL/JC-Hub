package com.jc.hub

import androidx.activity.ComponentActivity
import com.jc.hub.ui.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config

class ReturnTestActivity:ComponentActivity()
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class ReturnToHubTest {
 @Test fun sharedReturnRouteRequestsHubHomeAndFinishesPluginScreen(){
  val controller=Robolectric.buildActivity(ReturnTestActivity::class.java).setup();val a=controller.get()
  returnToHub(a)
  val intent=Shadows.shadowOf(a).nextStartedActivity
  assertEquals(Plugins.HUB,intent.component!!.packageName);assertTrue(intent.getBooleanExtra("hub_home",false));assertFalse(intent.hasExtra("plugin_id"));assertTrue(a.isFinishing);assertNotEquals(0,intent.flags and android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP)
  controller.pause().stop().destroy()
 }
}
