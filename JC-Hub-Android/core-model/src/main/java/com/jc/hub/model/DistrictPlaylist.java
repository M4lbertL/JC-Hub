package com.jc.hub.model;
import java.util.Random;
/** A separate three-track rotation per district; delta is active foreground time only. */
public final class DistrictPlaylist {
 public static final long ROTATE_MS=180000, CROSSFADE_MS=3500;
 private final Random random;private int district=-1,track=-1;private long elapsed;
 public DistrictPlaylist(Random random){this.random=random;}
 public int district(){return district;}public int track(){return track;}public long elapsed(){return elapsed;}
 public int enter(int district,int lastTrack){if(district<0||district>2)throw new IllegalArgumentException("District");this.district=district;track=next(lastTrack);elapsed=0;return track;}
 private int next(int last){return last<0||last>2?random.nextInt(3):(last+1+random.nextInt(2))%3;}
 public boolean advance(long delta,boolean active){if(!active||track<0)return false;elapsed+=Math.max(0,delta);if(elapsed<ROTATE_MS)return false;track=next(track);elapsed=0;return true;}
 public static double incomingGain(double t){return Math.sin(Math.max(0,Math.min(1,t))*Math.PI/2);}
 public static double outgoingGain(double t){return Math.cos(Math.max(0,Math.min(1,t))*Math.PI/2);}
}
