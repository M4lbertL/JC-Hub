package com.jc.hub.model;
import java.util.*;

/** The same articulated skeleton is used for live contact tests, rendering and jointed ragdoll motion. */
public final class NeonBody {
 public static final int HIP=0,SHOULDER=1,HEAD=2,LE=3,LH=4,RE=5,RH=6,LK=7,LF=8,RK=9,RF=10;
 public static final int[][] BONES={{0,1},{1,2},{1,3},{3,4},{1,5},{5,6},{0,7},{7,8},{0,9},{9,10}};
 public static final double[] RADII={8,8,12,4,4,4,4,5,5,5,5};
 public final double[] x=new double[11],y=new double[11];
 private final double[] oldX=new double[11],oldY=new double[11],length=new double[BONES.length];
 public boolean ragdoll=false;
 public final double[] footAngle=new double[2];
 public double sprintCycle=Double.NaN;
 public void pose(double cx,double base,double angle,double tuck,int shape,double crouch,double stride){pose(cx,base,angle,tuck,shape,crouch,stride,0);}
 public void pose(double cx,double base,double angle,double tuck,int shape,double crouch,double stride,double roll){
  if(ragdoll)return;sprintCycle=Double.NaN;footAngle[0]=footAngle[1]=Math.toRadians(angle);double[][] p=new double[11][2];
  p[0]=new double[]{0,0};p[1]=new double[]{2,25};p[2]=new double[]{4,41};
  // Tuck closes the hip/knee angle, pike stretches the legs forward, layout opens the arms overhead.
  double tx=shape==1?35:shape==2?11:1,ty=shape==1?-7:shape==2?-30:1;
  p[8]=new double[]{lerp(-10+stride,tx-5,tuck),lerp(-34+crouch+Math.max(0,stride)*.65,ty,tuck)};
  p[10]=new double[]{lerp(12-stride,tx+5,tuck),lerp(-34+crouch+Math.max(0,-stride)*.65,ty-3,tuck)};
  p[7]=knee(p[0],p[8],19.5,19.5);p[9]=knee(p[0],p[10],19.5,19.5);
  if(shape==2)for(int axis=0;axis<2;axis++){p[7][axis]=lerp(p[7][axis],(p[0][axis]+p[8][axis])*.5,tuck);p[9][axis]=lerp(p[9][axis],(p[0][axis]+p[10][axis])*.5,tuck);}
  p[4]=new double[]{lerp(-8-stride*.9,shape==2?-7:24,tuck),lerp(6,shape==2?54:11,tuck)};
  p[6]=new double[]{lerp(18+stride*.9,shape==2?12:28,tuck),lerp(1,shape==2?52:8,tuck)};
  p[3]=knee(p[1],p[4],17,17);p[5]=knee(p[1],p[6],17,17);
  if(shape==3){double spin=Math.toRadians(roll),cross=Math.cos(spin);for(int i=0;i<11;i++){double slim= i==2?0:i==1?0:p[i][0]*.3; p[i][0]=lerp(p[i][0],slim*cross,tuck);}for(int i:new int[]{8,10})p[i][1]=lerp(p[i][1],-34,tuck);p[7]=knee(p[0],p[8],19.5,19.5);p[9]=knee(p[0],p[10],19.5,19.5);for(int i:new int[]{3,4,5,6})p[i][0]*=1-tuck*.8;}
  double a=Math.toRadians(angle),co=Math.cos(a),si=Math.sin(a);
  for(int i=0;i<11;i++){x[i]=cx+p[i][0]*co-p[i][1]*si;y[i]=base+38-crouch+p[i][0]*si+p[i][1]*co;}
 }
 public void poseRunning(double cx,double base,double cycle,double speed,double anticipation){
  if(ragdoll)return;
  // Distance drives the complete gait, including acceleration and takeoff-window slow motion.
  // Anticipation no longer replaces the approved arm swing; aim remains the existing trajectory control.
  sprintCycle=cycle;NeonSprint.sample(cycle,x,y,footAngle);
  double drive=Math.max(0,Math.min(1,speed));drive=drive*drive*(3-2*drive);
  for(int i=1;i<=6;i++){x[i]=x[0]+(x[i]-x[0])*(.4+.6*drive);}

  for(int i=0;i<11;i++){x[i]+=cx;y[i]+=base;}
 }
 private static double lerp(double a,double b,double t){return a+(b-a)*t;}
 private static double[] knee(double[] root,double[] end,double a,double b){
  double dx=end[0]-root[0],dy=end[1]-root[1],d=Math.max(.001,Math.hypot(dx,dy));double reach=Math.min(a+b-.001,d);double along=(a*a-b*b+reach*reach)/(2*reach);double height=Math.sqrt(Math.max(0,a*a-along*along));double px=-dy/d,py=dx/d;if(px<0){px=-px;py=-py;}
  return new double[]{root[0]+dx/d*along+px*height,root[1]+dy/d*along+py*height};
 }
 public void crash(double vx,double vy,double omega){
  if(ragdoll)return;ragdoll=true;double rad=Math.toRadians(omega);
  for(int i=0;i<11;i++){oldX[i]=x[i]-(vx-rad*(y[i]-y[0]))/120;oldY[i]=y[i]-(vy+rad*(x[i]-x[0]))/120;}
  for(int i=0;i<BONES.length;i++){int a=BONES[i][0],b=BONES[i][1];length[i]=Math.hypot(x[b]-x[a],y[b]-y[a]);}
 }
 public void step(double dt,List<NeonRun.Roof> roofs,List<NeonRun.Obstacle> obstacles){
  for(int i=0;i<11;i++){double nx=x[i]+(x[i]-oldX[i])*.992,ny=y[i]+(y[i]-oldY[i])*.992-430*dt*dt;oldX[i]=x[i];oldY[i]=y[i];x[i]=nx;y[i]=ny;}
  for(int iteration=0;iteration<10;iteration++){
   for(int j=0;j<BONES.length;j++){int a=BONES[j][0],b=BONES[j][1];double dx=x[b]-x[a],dy=y[b]-y[a],d=Math.max(.001,Math.hypot(dx,dy));double correction=(d-length[j])/d*.5;x[a]+=dx*correction;y[a]+=dy*correction;x[b]-=dx*correction;y[b]-=dy*correction;}
   for(int i=0;i<11;i++){
    if(y[i]<-325+RADII[i]){y[i]=-325+RADII[i];oldX[i]=x[i]-(x[i]-oldX[i])*.7;oldY[i]=y[i]+(y[i]-oldY[i])*.15;}
    for(NeonRun.Roof roof:roofs)resolve(i,roof.left,roof.height-360,roof.right(),roof.height);
    for(NeonRun.Obstacle o:obstacles)resolve(i,o.left,o.bottom,o.right,o.top);
   }
  }
 }
 private void resolve(int i,double l,double b,double r,double t){
  double radius=RADII[i],cx=Math.max(l,Math.min(r,x[i])),cy=Math.max(b,Math.min(t,y[i]));double dx=x[i]-cx,dy=y[i]-cy,d=Math.hypot(dx,dy);if(d>=radius)return;
  if(d>.0001){double amount=(radius-d)/d;x[i]+=dx*amount;y[i]+=dy*amount;}else{
   double[] distances={Math.abs(x[i]-l),Math.abs(x[i]-r),Math.abs(y[i]-b),Math.abs(y[i]-t)};int nearest=0;for(int n=1;n<4;n++)if(distances[n]<distances[nearest])nearest=n;
   if(nearest==0)x[i]=l-radius;else if(nearest==1)x[i]=r+radius;else if(nearest==2)y[i]=b-radius;else y[i]=t+radius;
  }
  // Friction and inelastic impact: limbs keep moving through their joints rather than freezing.
  if(dy>=0){oldX[i]=x[i]-(x[i]-oldX[i])*.82;oldY[i]=y[i]+Math.abs(y[i]-oldY[i])*.08;}
 }
 public double maximumBoneError(){double max=0;for(int i=0;i<BONES.length;i++){int a=BONES[i][0],b=BONES[i][1];max=Math.max(max,Math.abs(Math.hypot(x[b]-x[a],y[b]-y[a])-length[i]));}return max;}
}
