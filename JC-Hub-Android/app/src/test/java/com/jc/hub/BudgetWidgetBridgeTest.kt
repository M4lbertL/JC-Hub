package com.jc.hub
import android.content.*
import android.net.Uri
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class BudgetWidgetBridgeTest {
 @Test fun budgetWidgetCanBeAddedAndItsAccountPrivacyAndNamedLayoutPersist(){
  val c=RuntimeEnvironment.getApplication();c.getSharedPreferences("home-layouts-v1",0).edit().clear().commit()
  val repo=HomeLayouts(c);val first=repo.active();val card=Panel(type="budget_credit",account="credit-1",hideBalances=true)
  repo.save(first.copy(widgets=first.widgets+card));assertEquals(card,HomeLayouts(c).active().widgets.last())
  repo.save(first.copy(name="Separate layout"),true);repo.apply(first.id);assertEquals(card,repo.active().widgets.last())
 }
 @Test fun providerAddsOnlyBudgetWidgetTypes(){
  val c=RuntimeEnvironment.getApplication();val provider=ToolPanelsProvider();val info=android.content.pm.ProviderInfo().apply{authority="$HUB_PACKAGE.panels";name=ToolPanelsProvider::class.java.name;packageName=c.packageName}
  provider.attachInfo(c,info)
  val before=HomeLayouts(c).active().widgets.size
  provider.insert(Uri.parse("content://$HUB_PACKAGE.panels/widgets"),ContentValues().apply{put("type","budget_account");put("account","chequing-1");put("size","half")})
  assertEquals(before+1,HomeLayouts(c).active().widgets.size);assertEquals("chequing-1",HomeLayouts(c).active().widgets.last().account)
  assertThrows(IllegalArgumentException::class.java){provider.insert(Uri.parse("content://$HUB_PACKAGE.panels/widgets"),ContentValues().apply{put("type","tasks_list")})}
 }
 @Test fun orbitDockPlacementAndSizesPersistWithoutDeletingTheOldLayout(){
  val c=RuntimeEnvironment.getApplication();c.getSharedPreferences("home-layouts-v1",0).edit().clear().commit()
  val repo=HomeLayouts(c);val previous=repo.active();val orbit=newPreset("Orbit Flow")
  val dock=orbit.widgets.first{it.type=="quick_tools"}.copy(size="compact")
  repo.save(orbit.copy(widgets=listOf(dock)+orbit.widgets.filterNot{it.type=="quick_tools"}),true)
  val reopened=HomeLayouts(c)
  assertEquals("quick_tools",reopened.active().widgets.first().type)
  assertEquals("compact",reopened.active().widgets.first().size)
  assertEquals("charcoal",reopened.active().style.palette)
  assertTrue(reopened.all().any{it.id==previous.id&&it.widgets==previous.widgets})
 }
}
