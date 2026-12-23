package com.jc.hub
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import android.view.View
import android.view.ViewGroup
import android.widget.Button

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class ScrollHelperTest {
 @Test fun savedChoicesChangeActualOverlay() {
  val controller=Robolectric.buildService(AutoScrollService::class.java).create()
  val service=controller.get()
  AutoScrollService::class.java.getDeclaredMethod("onServiceConnected").apply{isAccessible=true}.invoke(service)
  val opts=ScrollOptions(service)
  opts.enable("arrows",false);opts.enable("speed",true);opts.enable("collapse",true)
  service.configure("com.example.reader","Down",60)
  service.showControls()
  val field=AutoScrollService::class.java.getDeclaredField("panel").apply{isAccessible=true}
  val panel=field.get(service) as ViewGroup
  fun labels(v:View):List<String> = if(v is ViewGroup)(0 until v.childCount).flatMap{labels(v.getChildAt(it))} else listOfNotNull(v.contentDescription?.toString())
  Assert.assertTrue(labels(panel).contains("Play and tuck helper"))
  Assert.assertTrue(labels(panel).contains("Increase speed"))
  Assert.assertFalse(labels(panel).contains("Scroll up"))
  opts.enable("behavior",true);service.refreshOptions()
  val withMode=field.get(service) as ViewGroup
  (0 until withMode.childCount).map{withMode.getChildAt(it)}.first{it.contentDescription=="Switch scrolling behavior"}.performClick()
  Assert.assertTrue(ScrollOptions(service).pages)
  val feedbackField=AutoScrollService::class.java.getDeclaredField("feedbackView").apply{isAccessible=true}
  Assert.assertEquals("Mode: Step-by-step",(feedbackField.get(service) as android.widget.TextView).text.toString())
  val withSpeed=field.get(service) as ViewGroup
  (0 until withSpeed.childCount).map{withSpeed.getChildAt(it)}.first{it.contentDescription=="Increase speed"}.performClick()
  Assert.assertTrue((feedbackField.get(service) as android.widget.TextView).text.toString().contains("Speed: 70 steps/min"))
  opts.rate=90;opts.pages=false;opts.rate=30;opts.pages=true
  Assert.assertEquals(90,ScrollOptions(service).rate)
  opts.pages=false;Assert.assertEquals(30,ScrollOptions(service).rate)
  opts.enable("arrows",true);opts.opacity=.5f;service.refreshOptions()
  val updated=field.get(service) as ViewGroup
  Assert.assertTrue(labels(updated).contains("Scroll up"))
  Assert.assertEquals(.5f,updated.alpha,.01f)
  val collapse=(0 until updated.childCount).map{updated.getChildAt(it)}.first{it.contentDescription=="Collapse while paused"}
  collapse.performClick()
  val bubble=field.get(service) as ViewGroup
  Assert.assertEquals(1,bubble.childCount)
  Assert.assertEquals("Pause and expand helper",bubble.getChildAt(0).contentDescription)
  bubble.getChildAt(0).performClick()
  Assert.assertTrue(labels(field.get(service) as ViewGroup).contains("Play and tuck helper"))
  val active=AutoScrollService::class.java.getDeclaredField("running").apply{isAccessible=true}
  active.setBoolean(service,true)
  listOf("com.example.reader","com.example.browser").forEach {pkg->
   val event=android.view.accessibility.AccessibilityEvent.obtain(android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
   event.packageName=pkg;service.onAccessibilityEvent(event)
  }
  Assert.assertTrue("Switching apps must not stop scrolling",active.getBoolean(service))
  opts.buttonOrder=listOf("close","plus","play")+HelperButtons.ids
  opts.showButton("minus",false);service.refreshOptions()
  val ordered=labels(field.get(service) as ViewGroup)
  Assert.assertTrue(ordered.indexOf("Close helper")<ordered.indexOf("Play and tuck helper"))
  Assert.assertFalse(ordered.contains("Decrease speed"))
  Assert.assertEquals("close",ScrollOptions(service).buttonOrder.first())
  val lp=(feedbackField.get(service) as android.widget.TextView).layoutParams as android.view.WindowManager.LayoutParams
  Assert.assertEquals(android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,lp.type)
  Assert.assertTrue(lp.flags and android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0)
  service.hideControls();Assert.assertNull(feedbackField.get(service));controller.destroy()
 }
}
