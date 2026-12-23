package com.jc.hub.model;
import org.junit.Test;import static org.junit.Assert.*;
public class PrecisionStuntTest {
 private static final double[][] SOLUTIONS={{0,0,1,0.37,0.71},
{0,0,-1,0.37,0.68},
{0,1,1,0.37,0.76},
{0,1,-1,0.39,0.73},
{0,2,1,0.35,0.91},
{0,2,-1,0.37,0.85},
{1,0,1,0.19,0.72},
{1,0,-1,0.17,1.31},
{1,1,1,0.19,0.77},
{1,1,-1,0.21,0.73},
{1,2,1,0.19,0.90},
{1,2,-1,0.19,0.84},
{2,0,1,0.67,0.71},
{2,0,-1,0.67,0.68},
{2,1,1,0.65,0.78},
{2,1,-1,0.67,0.73},
{2,2,1,0.69,0.86},
{2,2,-1,0.67,0.86}};
 public static PrecisionStunt attempt(int scene,int trick,int direction,double q,double release,boolean rotate){
  PrecisionStunt s=new PrecisionStunt(scene);s.select(trick,direction);s.press();for(int i=0;i<Math.round(q*120);i++)s.step(1./120);s.release();
  for(int i=0;i<700&&s.phase==PrecisionStunt.Phase.AIR;i++){if(i==5&&rotate)s.press();if(i==Math.round(release*120))s.release();s.step(1./120);}return s;
 }
 @Test public void allThreeScenesHaveCleanPathsForThreeShapesAndBothDirections(){for(double[] p:SOLUTIONS){PrecisionStunt s=attempt((int)p[0],(int)p[1],(int)p[2],p[3],p[4],true);assertEquals(s.scene+"/"+s.trick+"/"+s.direction+": "+s.feedback,PrecisionStunt.Phase.SETTLE,s.phase);for(int i=0;i<80;i++)s.step(1./120);assertEquals(PrecisionStunt.Phase.SUCCESS,s.phase);assertTrue(s.flips>=1);}}
 @Test public void preparationNeverMovesTheCharacterAndPowerCaps(){PrecisionStunt s=new PrecisionStunt(0);s.press();for(int i=0;i<500;i++)s.step(1./120);assertEquals(100,s.x,0);assertEquals(0,s.y,0);assertEquals(1,s.power,0);assertEquals(PrecisionStunt.Phase.CHARGING,s.phase);}
 @Test public void cancellationCannotLaunch(){PrecisionStunt s=new PrecisionStunt(0);s.press();s.step(.02);s.cancel();s.release();assertEquals(PrecisionStunt.Phase.READY,s.phase);assertEquals(0,s.vx,0);}
 @Test public void landingWithoutAFlipIsRejected(){PrecisionStunt s=attempt(0,0,1,.53,.7,false);assertTrue(s.feedback,s.phase==PrecisionStunt.Phase.CRASH);assertTrue(s.feedback,s.feedback.contains("flip"));}
 @Test public void tooMuchPowerMissesTheTargetEvenWithRotation(){PrecisionStunt s=attempt(0,0,1,.95,.71,true);assertEquals(PrecisionStunt.Phase.CRASH,s.phase);assertTrue(s.feedback,s.feedback.contains("far")||s.feedback.contains("Past"));}
 @Test public void sceneHeightChangesTrajectoryAndResetKeepsTheSelectedMove(){PrecisionStunt s=new PrecisionStunt(1);assertEquals(140,s.startHeight,0);assertEquals(0,s.targetHeight,0);s.select(2,-1);s.press();s.step(.05);s.release();s.reset();assertEquals(PrecisionStunt.Phase.READY,s.phase);assertEquals(2,s.trick);assertEquals(-1,s.direction);assertEquals(s.startHeight,s.y,0);}
}
