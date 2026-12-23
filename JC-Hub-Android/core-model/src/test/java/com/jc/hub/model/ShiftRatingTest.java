package com.jc.hub.model;
import org.junit.Test;
import static org.junit.Assert.*;
public class ShiftRatingTest {
 @Test public void thresholdsAreExactForEverySizeAndLayout(){
  for(int size=2;size<=4;size++)for(UrbanGarage.Level l:GarageCampaign.forSize(size)){
   UrbanGarage s=new UrbanGarage(l);
   for(int extra=0;extra<=8;extra++){s.moves=l.par+extra;assertEquals(extra<=2?3:extra<=5?2:1,s.rating());assertEquals(0,s.stars());s.won=true;assertEquals(s.rating(),s.stars());s.won=false;}
  }
 }
 @Test public void undoRestoresRatingAndZeroDeltaNeverCounts(){
  UrbanGarage s=new UrbanGarage(GarageCampaign.LEVELS[1]);s.moves=s.level.par+2;
  assertFalse(s.move(0,0));assertEquals(3,s.rating());UrbanGarage.Move m=s.hint().get(0);assertTrue(s.move(m.car,m.delta));assertEquals(2,s.rating());assertTrue(s.undo());assertEquals(3,s.rating());
 }
}
