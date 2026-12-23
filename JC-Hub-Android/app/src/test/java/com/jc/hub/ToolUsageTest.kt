package com.jc.hub
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class ToolUsageTest {
 @Test fun mostUsedBeatsMostRecentAndPersists() {
  val context=RuntimeEnvironment.getApplication()
  val usage=ToolUsage(context)
  repeat(3){usage.record("autoscroll")};usage.record("notes")
  val restored=ToolUsage(context)
  Assert.assertEquals("autoscroll",restored.ranked().first())
  Assert.assertEquals(3L,restored.count("autoscroll"));Assert.assertEquals(1L,restored.count("notes"))
  usage.record("tasks")
  Assert.assertEquals(listOf("autoscroll","tasks","notes","budget","passwords","authenticator","pdf"),usage.ranked())
 }
 @Test fun unsupportedPagesDoNotBecomeToolsAndDefaultsAreStable() {
  val usage=ToolUsage(RuntimeEnvironment.getApplication())
  val initial=usage.ranked()
  listOf("home","tools","games","com.example.external").forEach{usage.record(it)}
  Assert.assertEquals(initial,usage.ranked())
  Assert.assertEquals(7,usage.ranked().size)
  Assert.assertEquals(0L,usage.count("com.example.external"))
  usage.record("notes");usage.reset();Assert.assertEquals(0L,usage.count("notes"));Assert.assertEquals(initial,usage.ranked())
 }
}
