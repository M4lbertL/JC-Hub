package com.jc.hub.model;
import org.junit.Test;
import java.util.Random;
import static org.junit.Assert.*;
public class DistrictPlaylistTest {
 @Test public void everyDistrictStaysInItsOwnThreeTracksAndAvoidsImmediateRepeat(){DistrictPlaylist p=new DistrictPlaylist(new Random(14));for(int d=0;d<3;d++){int track=p.enter(d,1);assertNotEquals(1,track);for(int i=0;i<20;i++){assertEquals(d,p.district());assertTrue(p.track()>=0&&p.track()<3);assertFalse(p.advance(179999,true));assertTrue(p.advance(1,true));assertNotEquals(track,p.track());track=p.track();}}}
 @Test public void backgroundAndPausedTimeDoNotRotate(){DistrictPlaylist p=new DistrictPlaylist(new Random(1));int track=p.enter(0,-1);assertFalse(p.advance(999999,false));assertEquals(0,p.elapsed());assertEquals(track,p.track());assertFalse(p.advance(100000,true));p.enter(1,track);assertEquals(1,p.district());assertEquals(0,p.elapsed());}
 @Test public void crossfadeIsContinuousAndEqualPower(){assertEquals(0,DistrictPlaylist.incomingGain(0),1e-9);assertEquals(1,DistrictPlaylist.outgoingGain(0),1e-9);assertEquals(1,DistrictPlaylist.incomingGain(1),1e-9);assertEquals(0,DistrictPlaylist.outgoingGain(1),1e-9);for(int i=0;i<=100;i++){double t=i/100.;double a=DistrictPlaylist.incomingGain(t),b=DistrictPlaylist.outgoingGain(t);assertEquals(1,a*a+b*b,1e-9);}}
}
