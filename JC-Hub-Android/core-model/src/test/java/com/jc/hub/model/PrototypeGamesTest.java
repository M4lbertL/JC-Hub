package com.jc.hub.model;
import org.junit.Test;import static org.junit.Assert.*;
public class PrototypeGamesTest {
 private static void advance(ArcadeMotion m,double seconds){for(int i=0;i<(int)(seconds*120);i++)m.step(1.0/120);}
 @Test public void flipCanReachFiveRoofsWithUprightLandings(){ArcadeMotion m=new ArcadeMotion("flipdistrict");
  for(int roof=0;roof<5;roof++){m.press();advance(m,.9);m.release();int n=0;while(m.air&&!m.failed&&n++<400)m.step(1.0/120);assertFalse("roof "+roof+" x "+m.x,m.failed);assertEquals(roof+1,m.landings);}assertTrue(m.won);}
 @Test public void flipRotationCanCompleteAFullTurn(){ArcadeMotion m=new ArcadeMotion("flipdistrict");m.press();advance(m,.1);m.release();m.press();advance(m,.75);m.release();while(m.air&&!m.failed)m.step(1.0/120);assertFalse(m.failed);assertEquals(1,m.landings);}
 @Test public void sidewaysLandingFails(){ArcadeMotion m=new ArcadeMotion("flipdistrict");m.press();advance(m,.1);m.release();m.press();advance(m,.2);m.release();advance(m,1.0);assertTrue(m.failed);}
 @Test public void runnerFailsWithoutInput(){for(String id:new String[]{"rooftoprush","shadowvault"}){ArcadeMotion m=new ArcadeMotion(id);advance(m,4);assertTrue(id,m.failed);}}
 @Test public void rooftopRunIsCompletable(){ArcadeMotion m=new ArcadeMotion("rooftoprush");for(int t=0;t<3600&&!m.failed&&!m.won;t++){
   double next=420+Math.max(0,Math.ceil((m.x-420)/300))*300;
   if(!m.air&&next-m.x<53)m.jump();m.step(1.0/120);
  }assertFalse("x="+m.x+" y="+m.y,m.failed);assertTrue(m.won);}
 @Test public void parkourIsCompletableWithJumpAndSlide(){ArcadeMotion m=new ArcadeMotion("shadowvault");for(int t=0;t<3600&&!m.failed&&!m.won;t++){
   int index=(int)Math.max(0,Math.ceil((m.x-452)/300));double obstacle=420+index*300;
   if(!m.air&&obstacle-m.x<55&&obstacle+32>m.x){if(index%2==0)m.jump();else m.duck();}m.step(1.0/120);
  }assertFalse("x="+m.x+" y="+m.y,m.failed);assertTrue(m.won);}
 @Test public void pausedInputCancelDoesNotStartJump(){ArcadeMotion m=new ArcadeMotion("flipdistrict");m.press();advance(m,.5);m.cancelInput();m.release();assertFalse(m.air);assertEquals(0,m.charge,0);}
 @Test public void everyGarageBoardHasLegalExit(){for(int l=0;l<3;l++){GaragePuzzle g=new GaragePuzzle(l);assertFalse(g.move(0,5));assertTrue(g.move(3,3));assertTrue(g.move(1,3));assertTrue(g.move(0,5));assertTrue(g.won);assertEquals(3,g.moves);}}
 @Test public void garageBlocksCollisionAndBounds(){GaragePuzzle g=new GaragePuzzle(0);String s=g.encode();assertFalse(g.move(0,-1));assertFalse(g.move(0,1));assertFalse(g.move(1,-1));assertEquals(s,g.encode());assertEquals(0,g.moves);}
 @Test public void garageCanRestoreUndoAndRejectCorruptLayout(){GaragePuzzle g=new GaragePuzzle(0);String s=g.encode();g.move(3,3);g.restore(s,0);assertEquals(s,g.encode());g.restore("nope",9);assertEquals(s,g.encode());}
 @Test public void allEchoRoundsHaveConnectedUniqueRoutesAndCanWin(){for(int r=1;r<=10;r++){EchoMemory e=new EchoMemory(r);java.util.Set<Integer> seen=new java.util.HashSet<>();int prev=-1;for(int tile:e.path){assertTrue(seen.add(tile));if(prev>=0)assertEquals(1,Math.abs(prev/4-tile/4)+Math.abs(prev%4-tile%4));prev=tile;e.tap(tile);}assertTrue(e.won);assertFalse(e.failed);}}
 @Test public void wrongEchoTileFailsWithoutAdvancing(){EchoMemory e=new EchoMemory(1);e.tap(0);assertTrue(e.failed);assertEquals(0,e.progress);e.tap(12);assertEquals(0,e.progress);}
}
