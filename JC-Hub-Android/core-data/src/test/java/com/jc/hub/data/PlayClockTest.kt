package com.jc.hub.data
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class PlayClockTest{
 @Test fun recordsOnlyForegroundTimeAndDoesNotDoubleCountStop(){
  val c=RuntimeEnvironment.getApplication();val clock=PlayClock(c)
  clock.start();ShadowSystemClock.advanceBy(Duration.ofSeconds(5));clock.tick();ShadowSystemClock.advanceBy(Duration.ofSeconds(3));clock.stop()
  val p=c.getSharedPreferences("game-playtime",0);Assert.assertEquals(8000L,p.getLong("total",0))
  ShadowSystemClock.advanceBy(Duration.ofSeconds(20));clock.stop();Assert.assertEquals(8000L,p.getLong("total",0))
  clock.start();ShadowSystemClock.advanceBy(Duration.ofSeconds(2));clock.stop();Assert.assertEquals(10000L,p.getLong("total",0))
 }
}
