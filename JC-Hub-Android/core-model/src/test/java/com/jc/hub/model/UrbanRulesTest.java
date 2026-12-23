package com.jc.hub.model;
import org.junit.*;
import java.util.*;
import static org.junit.Assert.*;
public class UrbanRulesTest {
 @Test public void uniqueBoardsAndAllTwentyDesignsAppear(){
  Set<String> boards=new HashSet<>();Set<Integer> designs=new HashSet<>();int previous=0;
  for(UrbanGarage.Level l:GarageCampaign.LEVELS){String[] parts=l.layout().split(";");Arrays.sort(parts);assertTrue(boards.add(String.join(";",parts)));UrbanGarage s=new UrbanGarage(l);for(int i=0;i<s.positions.length;i++){int design=s.design(i,5);assertEquals(l.pieces[i].length,UrbanGarage.vehicleLength(design));designs.add(design);}}
  assertEquals(45,boards.size());for(int length=2;length<=4;length++)for(UrbanGarage.Level q:GarageCampaign.forSize(length)){UrbanGarage g=new UrbanGarage(q);for(int i=0;i<g.positions.length;i++)designs.add(g.design(i,5));}assertEquals(20,designs.size());assertEquals(1,GarageCampaign.LEVELS[0].par);assertTrue(GarageCampaign.LEVELS[44].par>=20);
 }
 @Test public void blockedMovesDoNotChangeStateAndUndoRestoresExactly(){
  UrbanGarage s=new UrbanGarage(GarageCampaign.LEVELS[1]);long initial=UrbanGarage.encode(s.positions);
  assertFalse(s.move(0,-1));assertFalse(s.move(-1,1));assertFalse(s.move(0,0));assertFalse(s.move(0,7));assertEquals(initial,UrbanGarage.encode(s.positions));assertEquals(0,s.moves);
  UrbanGarage.Move v=s.hint().get(0);assertTrue(s.move(v.car,v.delta));assertEquals(1,s.moves);assertTrue(s.undo());assertEquals(initial,UrbanGarage.encode(s.positions));assertEquals(0,s.moves);
 }
 @Test public void restoreRejectsOverlapAndBadCoordinatesWithoutErasingCurrentGame(){
  UrbanGarage s=new UrbanGarage(GarageCampaign.LEVELS[1]);int[] original=s.positions.clone();int[] bad=original.clone();bad[0]=-1;assertFalse(s.restore(bad,2,false));bad=original.clone();bad[2]=2;bad[0]=4;assertFalse(s.restore(bad,2,false));assertArrayEquals(original,s.positions);
  UrbanGarage.Move v=s.hint().get(0);s.move(v.car,v.delta);int[] progress=s.positions.clone();assertTrue(new UrbanGarage(s.level).restore(progress,1,true));
 }
 @Test public void starsRewardMoveTargetAndCosmeticChoiceDoesNotChangeRules(){
  UrbanGarage.Level l=GarageCampaign.LEVELS[0];UrbanGarage s=new UrbanGarage(l);long state=UrbanGarage.encode(s.positions);
  for(int id=0;id<20;id++){UrbanGarage g=new UrbanGarage(GarageCampaign.forSize(UrbanGarage.vehicleLength(id))[0]);assertEquals(id,g.design(0,id));assertEquals(state,UrbanGarage.encode(s.positions));}
  s.moves=4;assertTrue(s.move(0,5));assertEquals(2,s.stars());
 }
 @Test public void fixedObjectsBlockSlidesAndAppearAfterTutorial(){
  UrbanGarage.Level l=new UrbanGarage.Level(0,"H220",1,"","22110");UrbanGarage s=new UrbanGarage(l);
  assertFalse(s.move(0,1));assertFalse(s.move(0,5));assertEquals(0,s.limit(0,1));assertEquals(0,s.moves);
  assertEquals(42,Arrays.stream(GarageCampaign.LEVELS).filter(v->v.obstacles.length>0).count());
  Set<Integer> types=new HashSet<>();for(UrbanGarage.Level level:GarageCampaign.LEVELS)for(UrbanGarage.Obstacle o:level.obstacles)types.add(o.type);assertEquals(6,types.size());
 }
}
