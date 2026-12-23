package com.jc.hub.model;
import org.junit.Test;
import static org.junit.Assert.*;

/** Movement invariants, independent of artwork details or exact chosen pose coordinates. */
public class NeonAnimationTest {
 @Test public void runCycleClosesAndStanceFootTracksWorldGround(){
  NeonBody a=new NeonBody(),b=new NeonBody();
  a.poseRunning(0,0,0,1,0);b.poseRunning(0,0,1,1,0);
  for(int i=0;i<11;i++){assertEquals(a.x[i],b.x[i],1e-7);assertEquals(a.y[i],b.y[i],1e-7);}
  for(int leg=0;leg<2;leg++)for(int n=1;n<310;n++){
   double c=n*.001,phase=c-leg*.5;int foot=leg==0?NeonBody.LF:NeonBody.RF;
   a.poseRunning(NeonSprint.STRIDE*c,0,phase,1,0);b.poseRunning(NeonSprint.STRIDE*(c+.0001),0,phase+.0001,1,0);
   double aa=a.footAngle[leg],ba=b.footAngle[leg];
   double ax=a.x[foot]+7*Math.cos(aa)+3*Math.sin(aa),bx=b.x[foot]+7*Math.cos(ba)+3*Math.sin(ba);
   assertEquals("Planted toe must not skate",ax,bx,1e-7);
   assertEquals("Toe stays at roof height",0,a.y[foot]+7*Math.sin(aa)-3*Math.cos(aa),1e-7);
  }
 }
 @Test public void poseTransitionsDoNotSnapJointsDuringTakeoffOrLanding(){
  NeonRun r=new NeonRun(0);r.configure(true,31,false);
  while(r.x<r.roofs.get(0).right()-38)r.step(1./120);
  r.press();r.aimBy((r.aimAngle-48)/.75);
  double[] x=r.body.x.clone(),y=r.body.y.clone();r.release();r.step(1./120);
  double root=Math.hypot(r.x-(r.roofs.get(0).right()-38),r.y);
  for(int i=0;i<11;i++)assertTrue("Takeoff joint "+i,Math.hypot(r.body.x[i]-x[i],r.body.y[i]-y[i])<root+4);
  // A plain jump is enough; there is no forced flip or target-ring gate.
  while(r.phase==NeonRun.Phase.AIR)r.step(1./120);
  assertEquals(r.feedback,NeonRun.Phase.LAND,r.phase);
  x=r.body.x.clone();y=r.body.y.clone();r.step(1./120);
  for(int i=0;i<11;i++)assertTrue("Landing joint "+i,Math.hypot(r.body.x[i]-x[i],r.body.y[i]-y[i])<5);
 }
 @Test public void everyLowerSolidHasAContinuousFoundationAndAnOpenAperture(){
  for(int l=0;l<NeonRun.LEVELS;l++){
   NeonRun r=new NeonRun(l);
   for(NeonRun.Obstacle o:r.obstacles){
    if(o.kind==0){assertTrue(o.bottom<=-1000);continue;}
    NeonRun.Obstacle mate=null;
    for(NeonRun.Obstacle other:r.obstacles)if(other!=o&&other.jump==o.jump&&other.kind==o.kind&&other.left==o.left)mate=other;
    assertNotNull("Paired clearance structure",mate);
    NeonRun.Obstacle lower=o.bottom<mate.bottom?o:mate,upper=o.bottom<mate.bottom?mate:o;
    assertTrue("Solid pier below the opening",lower.bottom<=-1000);
    assertTrue("The intended opening stays clear",upper.bottom-lower.top>=80);
   }
  }
 }
}
