package com.jc.hub.model;
/** Five moves: hold=Tuck, right=Pike, up=Layout, left=Barrel, down=Double. */
public final class NeonGestures {
 private NeonGestures(){}
 public static int trick(double dx,double dy){if(!Double.isFinite(dx)||!Double.isFinite(dy)||Math.hypot(dx,dy)<24)return -2;return Math.abs(dy)>=Math.abs(dx)?(dy>0?4:2):dx>0?1:3;}
}
