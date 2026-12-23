package com.jc.hub
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class HubArtworkTest {
 @Test fun preloadPreservesHighDefinitionTransparentArtwork() {
  val r=RuntimeEnvironment.getApplication().resources
  HubArtwork.preload(r)
  val logo=HubArtwork.logo(r)
  Assert.assertTrue(logo.width>=1700);Assert.assertTrue(logo.height>=850)
  Assert.assertEquals(2f,logo.width.toFloat()/logo.height,.01f)
  Assert.assertTrue(logo.hasAlpha());Assert.assertEquals(0,android.graphics.Color.alpha(logo.getPixel(0,0)))
  Assert.assertSame(logo,HubArtwork.logo(r))
  Assert.assertTrue(HubArtwork.icons(r).hasAlpha())
  Assert.assertTrue(HubArtwork.banner(r).width>=1024)
 }
}
