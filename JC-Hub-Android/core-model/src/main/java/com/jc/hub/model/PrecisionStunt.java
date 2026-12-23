package com.jc.hub.model;
import java.util.*;
/** Fresh stationary stunt model. No running states or legacy campaign mutation. */
public final class PrecisionStunt {
 public enum Phase{READY,CHARGING,AIR,SETTLE,SUCCESS,CRASH,FAIL}
 public static final String[] NAMES={"First precision flip","Rooftop drop","Higher ledge"};
 public static final double G=430;
 public final int scene;public final double startX=100,startHeight,targetX,targetHeight,zone=42;
 public final List<NeonRun.Roof> platforms;public final NeonBody body=new NeonBody();
 public Phase phase=Phase.READY;public double x,y,vx,vy,angle,omega,tuck,power,aim=55,time,age,airTime,error;public int trick=0,direction=1,flips,stars,event;
 public boolean held;public String feedback="Hold the playfield to crouch and prepare";
 public PrecisionStunt(int scene){if(scene<0||scene>2)throw new IllegalArgumentException("Unknown stunt");this.scene=scene;startHeight=scene==1?140:0;targetHeight=scene==2?80:0;targetX=scene==1?360:330;
  platforms=List.of(new NeonRun.Roof(20,145,startHeight,60,42,0,false),new NeonRun.Roof(250,275,targetHeight,80,42,0,false));reset();}
 public void reset(){body.ragdoll=false;phase=Phase.READY;x=startX;y=startHeight;vx=vy=angle=omega=tuck=power=time=age=airTime=error=0;held=false;flips=stars=0;feedback="Hold to prepare · release to jump";pose();event++;}
 public void select(int shape,int sign){if(phase==Phase.READY){trick=Math.max(0,Math.min(2,shape));direction=sign<0?-1:1;}}
 public void press(){if(phase==Phase.READY){phase=Phase.CHARGING;power=0;age=0;held=true;}else if(phase==Phase.AIR)held=true;}
 public void aimBy(double dy){if(phase==Phase.CHARGING&&Double.isFinite(dy))aim=Math.max(40,Math.min(78,aim-dy*.45));}
 public void release(){if(phase==Phase.CHARGING){double speed=230+190*power,a=Math.toRadians(aim);vx=speed*Math.cos(a);vy=speed*Math.sin(a);phase=Phase.AIR;age=airTime=0;feedback="Hold to rotate · release to open";event++;}held=false;}
 public void cancel(){held=false;if(phase==Phase.CHARGING){phase=Phase.READY;power=0;pose();}}
 private static double mix(double a,double b,double t){return a+(b-a)*t;}
 private static void joint(double[][] p,int root,int end,int bend,double length){
  double dx=p[end][0]-p[root][0],dy=p[end][1]-p[root][1],d=Math.max(.001,Math.hypot(dx,dy));
  double along=d*.5,side=Math.sqrt(Math.max(0,length*length-along*along));
  // One anatomical branch through the whole motion; never switch when the ankle crosses the hip.
  p[bend]=new double[]{p[root][0]+dx*.5-dy/d*side,p[root][1]+dy*.5+dx/d*side};
 }
 private void pose(){
  if(body.ragdoll)return;
  double prep=phase==Phase.CHARGING?power:phase==Phase.AIR?power*Math.max(0,1-airTime/.10):0;
  double crouch=16*prep+(phase==Phase.SETTLE?5*Math.sin(Math.PI*Math.min(1,age/.45)):0);
  double t=tuck*tuck*(3-2*tuck);double[][] p=new double[11][2];
  p[0]=new double[]{0,0};p[1]=new double[]{2+5*prep,25};p[2]=new double[]{4+4*prep,41};
  double[][] feet=trick==1?new double[][]{{31,-7},{35,-10}}:trick==2?new double[][]{{-8,-36},{10,-36}}:new double[][]{{9,-6},{15,-9}};
  p[8]=new double[]{mix(-10,feet[0][0],t),mix(-34+crouch,feet[0][1],t)};
  p[10]=new double[]{mix(12,feet[1][0],t),mix(-34+crouch,feet[1][1],t)};
  joint(p,0,8,7,19.5);joint(p,0,10,9,19.5);
  double[][] hands=trick==2?new double[][]{{-6,55},{10,53}}:trick==1?new double[][]{{26,12},{30,9}}:new double[][]{{14,15},{23,12}};
  p[4]=new double[]{mix(-8-5*prep,hands[0][0],t),mix(6,hands[0][1],t)};
  p[6]=new double[]{mix(18-5*prep,hands[1][0],t),mix(1,hands[1][1],t)};
  joint(p,1,4,3,17);joint(p,1,6,5,17);
  double a=Math.toRadians(angle),co=Math.cos(a),si=Math.sin(a);
  for(int i=0;i<11;i++){body.x[i]=x+p[i][0]*co-p[i][1]*si;body.y[i]=y+38-crouch+p[i][0]*si+p[i][1]*co;}
  body.sprintCycle=Double.NaN;body.footAngle[0]=body.footAngle[1]=a;
 }
 private void fail(String why){feedback=why;phase=Phase.CRASH;age=0;held=false;body.crash(vx,vy,omega);event++;}
 public void step(double dt){if(!Double.isFinite(dt)||dt<=0||dt>.05)return;time+=dt;age+=dt;
  if(phase==Phase.READY)return;
  if(phase==Phase.CHARGING){power=Math.min(1,power+dt);pose();return;}
  if(phase==Phase.CRASH){body.step(dt,platforms,List.of());if(age>1.5){phase=Phase.FAIL;event++;}return;}
  if(phase==Phase.FAIL||phase==Phase.SUCCESS)return;
  if(phase==Phase.SETTLE){angle*=Math.exp(-dt*14);tuck*=Math.exp(-dt*16);pose();if(age>.45){phase=Phase.SUCCESS;feedback=stars==3?"PERFECT STICK":"CLEAN LANDING";event++;}return;}
  double[] oldY=body.y.clone();
  airTime+=dt;double target=held?1:0;tuck+=(target-tuck)*(1-Math.exp(-dt*16));
  double spin=held?direction*(trick==2?440:trick==1?520:560):0;
  omega+=(spin-omega)*(1-Math.exp(-dt*(held?14:16)));angle+=omega*dt;
  vy-=G*dt;x+=vx*dt;y+=vy*dt;pose();flips=(int)Math.floor((Math.abs(angle)+12)/360);
  for(int i=0;i<11;i++){
   if(body.x[i]+NeonBody.RADII[i]>=250&&body.x[i]-NeonBody.RADII[i]<=525&&body.y[i]<targetHeight-NeonBody.RADII[i]&&oldY[i]<targetHeight&&x<260){fail("Not enough height · aim higher or add power");return;}
  }
  if(vy<0){
   boolean feet=false;
   for(int i=0;i<11;i++){
    double radius=NeonBody.RADII[i];
    if(body.x[i]>=250&&body.x[i]<=525&&oldY[i]-radius>=targetHeight-.6&&body.y[i]-radius<=targetHeight){
     if(i!=8&&i!=10){fail(i==2?"Head-first · open earlier":"Body contact · open before landing");return;}feet=true;
    }
   }
   if(feet){
    double upright=Math.abs(Math.IEEEremainder(angle,360));error=(body.x[8]+body.x[10])*.5-targetX;
    if(Math.abs(error)>zone||body.x[8]<targetX-zone||body.x[10]>targetX+zone){fail(error<0?"Too short · add power":"Too far · reduce power");return;}
    if(flips<1){fail("Complete at least one full flip");return;}
    if(upright>20||tuck>.25){fail(upright>20?"Rotation not upright · change opening time":"Still tucked · release to extend");return;}
    x=(body.x[8]+body.x[10])*.5;y=targetHeight;vx=vy=omega=0;held=false;angle=Math.IEEEremainder(angle,360);phase=Phase.SETTLE;age=0;
    stars=1+(Math.abs(error)<22?1:0)+(Math.abs(error)<12&&upright<10?1:0);feedback="STICK · hold steady";event++;return;
   }
  }
  if(y<Math.min(startHeight,targetHeight)-170||x>570){fail(x<targetX?"Short of the landing zone":"Past the landing zone");}
 }
}
