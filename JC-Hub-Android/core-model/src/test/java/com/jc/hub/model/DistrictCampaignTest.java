package com.jc.hub.model;
import org.junit.Test;import static org.junit.Assert.*;import java.util.*;
public class DistrictCampaignTest {
 @Test public void threeDistrictsHaveTwelveNamedLevelsAndFourFacadeVariantsEach(){
  assertEquals(36,NeonRun.LEVELS);assertEquals(3,NeonRun.DISTRICTS.length);
  Set<String> names=new HashSet<>();
  for(int d=0;d<3;d++){Set<Integer> variants=new HashSet<>();
   for(int l=0;l<12;l++){NeonRun r=new NeonRun(d*12+l);assertEquals(d,r.district());assertEquals(l,r.localLevel());assertTrue(names.add(NeonRun.NAMES[r.level]));for(int j=0;j<r.roofs.size();j++)variants.add(r.buildingVariant(j));}
   assertEquals(4,variants.size());
  }
 }
 @Test public void landingCarriesMomentumAndCompletesRecoveryWithoutStopping(){
  NeonRun r=new NeonRun(0);r.configure(true,31,false);r.unlockedShapes=31;
  while(r.x<r.roofs.get(0).right()-38)r.step(1./120);r.press();r.aimBy((r.aimAngle-48)/.75);r.release();
  for(int k=0;k<700&&r.phase==NeonRun.Phase.AIR;k++){if(k==5)r.press();if(k==62)r.release();r.step(1./120);}
  assertEquals(r.feedback,NeonRun.Phase.LAND,r.phase);double x=r.x;assertTrue(r.vx>0);
  for(int i=0;i<32;i++)r.step(1./120);assertTrue(r.x>x+10);assertEquals(NeonRun.Phase.APPROACH,r.phase);assertTrue(r.vx>0);
 }
 @Test public void lowKneeRunHasReachableLegsAndAirborneIntervals(){
  boolean flight=false;double[] x=new double[11],y=new double[11],feet=new double[2];
  for(int n=0;n<2000;n++){double c=n/2000.;NeonSprint.sample(c,x,y,feet);boolean airborne=true;
   for(int leg=0;leg<2;leg++){int f=leg==0?8:10;double a=feet[leg];double toe=y[f]+7*Math.sin(a)-3*Math.cos(a),heel=y[f]-4*Math.sin(a)-3*Math.cos(a);if(Math.min(toe,heel)<=.1)airborne=false;}
   if(airborne)flight=true;
   for(int i=0;i<11;i++){assertTrue(Double.isFinite(x[i]));assertTrue(Double.isFinite(y[i]));}
   for(int f:new int[]{8,10})assertTrue(Math.hypot(x[f]-x[0],y[f]-y[0])<49.1);
  }assertTrue(flight);
 }
}
