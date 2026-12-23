package com.jc.hub.model;
import org.junit.Test;
import static org.junit.Assert.*;
public class SmoothMotionTest {
 @Test public void shortTailDoesNotConsumeAFullChunk() {
  var p=SmoothMotion.plan(200,101,200,900,200,100,1000);
  assertTrue(p.reset);assertEquals(1,p.firstMs);assertEquals(100,p.firstY,0);
  assertEquals(400,p.nextMs);assertEquals(500,p.nextY,0);
 }
 @Test public void ordinaryChunksKeepDistanceProportionalToTime() {
  var p=SmoothMotion.plan(200,900,200,900,200,100,240);
  assertFalse(p.reset);assertEquals(800,p.firstMs);assertEquals(708,p.firstY,.001);
 }
 @Test public void resetsStayInLaneForEveryDirectionAndExtremeSpeeds() {
  for(String d:new String[]{"Up","Down","Left","Right"})for(double speed:new double[]{10,60,500,1000,Integer.MAX_VALUE}){
   float[] a=ScrollPolicy.path(d);float sx=a[0]*1000,sy=a[1]*1000,ex=a[2]*1000,ey=a[3]*1000;
   var p=SmoothMotion.plan(ex,ey,sx,sy,ex,ey,speed);
   assertTrue(p.reset);assertTrue(p.firstMs>0&&p.nextMs>0);
   assertTrue(p.nextX>=Math.min(sx,ex)&&p.nextX<=Math.max(sx,ex));
   assertTrue(p.nextY>=Math.min(sy,ey)&&p.nextY<=Math.max(sy,ey));
   assertTrue(Math.hypot(p.nextX-sx,p.nextY-sy)>0);
  }
 }
 @Test public void rejectsInvalidSpeedOrEmptyLane() {
  for(double speed:new double[]{0,-1,Double.NaN,Double.POSITIVE_INFINITY})try{SmoothMotion.plan(1,1,1,1,1,10,speed);fail();}catch(IllegalArgumentException expected){}
  try{SmoothMotion.plan(1,1,1,1,1,1,60);fail();}catch(IllegalArgumentException expected){}
 }
}
