package com.jc.hub
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class HomeLayoutsTest{
 private val c get()=RuntimeEnvironment.getApplication()
 @Test fun namedLayoutsKeepIndependentWidgetsAndThemesAcrossRestart(){
  val store=HomeLayouts(c);val first=store.active();Assert.assertEquals("Everyday",first.name)
  val custom=store.save(first.copy(name="My focus",widgets=first.widgets.reversed()+Panel(type="tasks_list",size="compact"),style=HomeStyle("light","violet",false)),true)
  val reopened=HomeLayouts(c);Assert.assertEquals(custom,reopened.active());Assert.assertNotEquals(first.id,custom.id)
  reopened.apply(first.id);Assert.assertEquals(first,reopened.active())
  Assert.assertEquals(custom,reopened.all().first{it.id==custom.id})
 }
 @Test fun duplicateRenameAndDeleteDoNotTouchOriginalOrAppData(){
  com.jc.hub.data.HubStore(c).use{it.save("notes","Keep me","Body")}
  val store=HomeLayouts(c);val original=store.active();val clone=store.duplicate(original.id)
  Assert.assertEquals(2,store.all().size);Assert.assertNotEquals(original.id,clone.id)
  store.save(clone.copy(name="Second"));store.apply(clone.id);store.delete(clone.id)
  Assert.assertEquals(original,store.active());Assert.assertEquals("Keep me",com.jc.hub.data.HubStore(c).use{it.list("notes").single().title})
  Assert.assertThrows(IllegalArgumentException::class.java){store.delete(original.id)}
 }
 @Test fun duplicateNamesAndBlankNamesLeaveSavedLayoutUntouched(){
  val store=HomeLayouts(c);val first=store.active()
  Assert.assertThrows(IllegalArgumentException::class.java){store.save(first.copy(name="everyday"),true)}
  Assert.assertThrows(IllegalArgumentException::class.java){store.save(first.copy(name="  "))}
  Assert.assertEquals(listOf(first),store.all())
 }
 @Test fun widgetInstancesAndMissingAppsStayInSavedArrangement(){
  val store=HomeLayouts(c);val first=store.active();val card=Panel(type="tasks_list",size="half")
  val saved=store.save(first.copy(widgets=listOf(card,Panel(type="tasks_list",size="compact")),shortcuts=listOf("notes")))
  Assert.assertEquals(2,HomeLayouts(c).active().widgets.size);Assert.assertEquals(saved,HomeLayouts(c).active())
  Assert.assertTrue(loadDashboard(c).installed.isEmpty())
  Assert.assertEquals(saved,HomeLayouts(c).active())
 }
}
