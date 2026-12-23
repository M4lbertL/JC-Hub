package com.jc.hub
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.PathMeasure
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class SmoothGestureTest {
 @Test fun resetIsOnePacketWithNonOverlappingPointers() {
  val previous=GestureDescription.StrokeDescription(Path().apply{moveTo(200f,300f);lineTo(200f,101f)},0,199,true)
  val packet=smoothPacket(previous,200f,101f,200f,900f,200f,100f,1000.0)
  Assert.assertEquals(2,packet.gesture.strokeCount)
  val old=packet.gesture.getStroke(0);val next=packet.gesture.getStroke(1)
  Assert.assertFalse(old.willContinue());Assert.assertEquals(1L,old.duration)
  Assert.assertEquals(old.startTime+old.duration+1,next.startTime)
  Assert.assertTrue(next.willContinue());Assert.assertSame(next,packet.tail)
  Assert.assertEquals(400f,PathMeasure(next.path,false).length,.01f)
 }
 @Test fun heldPointerContinuesFromTheExactPreviousEndpoint() {
  val first=smoothPacket(null,200f,900f,200f,900f,200f,100f,240.0)
  val second=smoothPacket(first.tail,first.x,first.y,200f,900f,200f,100f,240.0)
  Assert.assertEquals(1,second.gesture.strokeCount);Assert.assertTrue(second.tail.willContinue())
  val point=FloatArray(2);PathMeasure(second.tail.path,false).getPosTan(0f,point,null)
  Assert.assertEquals(first.x,point[0],.001f);Assert.assertEquals(first.y,point[1],.001f)
  Assert.assertEquals(192f,PathMeasure(second.tail.path,false).length,.01f)
 }
 @Test fun repeatedResetsAlwaysLeaveAValidContinuation() {
  var previous:GestureDescription.StrokeDescription?=null;var x=200f;var y=900f
  repeat(30){val packet=smoothPacket(previous,x,y,200f,900f,200f,100f,1000.0)
   Assert.assertTrue(packet.tail.willContinue());Assert.assertTrue(packet.gesture.strokeCount in 1..2)
   Assert.assertTrue(packet.y in 100f..900f);previous=packet.tail;x=packet.x;y=packet.y
  }
 }
}
