package com.jc.hub.model;
import org.junit.*;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import java.util.*;
import static org.junit.Assert.*;
@RunWith(Parameterized.class)
public class UrbanCampaignTest {
 @Parameterized.Parameters(name="size {1} / level {0}") public static Collection<Object[]> levels(){List<Object[]> a=new ArrayList<>();for(int size=2;size<=4;size++)for(int i=0;i<45;i++)a.add(new Object[]{i,size});return a;}
 private final int index,size;public UrbanCampaignTest(int index,int size){this.index=index;this.size=size;}
 @Test public void shortestSolutionClearsValidBoardAndEarnsThreeStars(){
  UrbanGarage.Level l=GarageCampaign.forSize(size)[index];UrbanGarage s=new UrbanGarage(l);
  assertTrue(UrbanGarage.valid(l,s.positions,false));for(int car=0;car<l.pieces.length;car++)assertEquals(l.pieces[car].length,UrbanGarage.vehicleLength(s.design(car,5)));List<UrbanGarage.Move> solution=UrbanGarage.solve(l,s.positions,250000);
  assertEquals(l.par,solution.size());assertEquals(index,l.index);
  for(UrbanGarage.Move v:solution){assertTrue(s.move(v.car,v.delta));assertTrue(UrbanGarage.valid(l,s.positions,true));}
  assertTrue(s.won);assertEquals(l.par,s.moves);assertEquals(3,s.stars());assertFalse(s.move(0,1));
  assertTrue(s.undo());assertFalse(s.won);assertEquals(l.par-1,s.moves);assertFalse(s.hint().isEmpty());
 }
}
