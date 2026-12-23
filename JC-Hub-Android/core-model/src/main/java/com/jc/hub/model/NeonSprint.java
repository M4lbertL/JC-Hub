package com.jc.hub.model;

/** District runner: compact recovery and distance-driven foot contacts. Coordinates are ground-relative, with y pointing up.
 * One cycle is a complete left/right pair; phase advances by actual world distance. */
public final class NeonSprint {
 public static final double STRIDE=104, STANCE=.38;
 private static final double[] HP={0,.14,.36,.62,.8,1}, HY={46,44,45,48,48.3,46};
 private static final double[] AP={0,.12,.32,.5,.62,.82,1}, AV={-40,-36,-5,41,36,6,-40};
 private static final double[] K={STANCE,.46,.54,.64,.72,.80,.88,.94,.97,1};
 private static final double OFF=-.45;
 private static final double END_X=14-STRIDE*STANCE+7-(7*Math.cos(OFF)+3*Math.sin(OFF));
 private static final double END_Y=3*Math.cos(OFF)-7*Math.sin(OFF);
 private static final double[] FX={END_X,-29,-23,-10,3,14,19,18,16,14};
 private static final double[] FY={END_Y,14,23,25,21,16,10,6,4.2,3};
 private static final double[] FA={OFF,-.9,-1.05,-.65,-.2,.08,.12,.05,0,0};
 private NeonSprint(){}
 public static double wrap(double t){return t-Math.floor(t);}
 public static double shoulderHeight(double cycle){
  double c=wrap(cycle),hip=hip(c),lean=lean(c);
  return hip+Math.cos(lean)*25;
 }
 private static double hip(double c){return 44.5+(loop(HP,HY,c*2)-46)*.55;}
 private static double lean(double c){return Math.toRadians(16+1.0*Math.sin(c*4*Math.PI-.3));}
 public static void sample(double cycle,double[] x,double[] y,double[] feet){
  double c=wrap(cycle),h=hip(c),lean=lean(c);
  x[0]=Math.sin(c*4*Math.PI+.3)*.25;y[0]=h;
  x[1]=x[0]+Math.sin(lean)*25+Math.sin(c*2*Math.PI-.5)*.65;y[1]=h+Math.cos(lean)*25;
  double delayed=hip(wrap(c-.035));
  x[2]=x[1]+5.5;y[2]=y[1]+11.5+(delayed-h)*.35-(h-44.5)*.28;
  for(int leg=0;leg<2;leg++){
   double ph=wrap(c+leg*.5),a,fx,fy;int foot=leg==0?8:10;
   if(ph<=STANCE){double t=Math.max(0,Math.min(1,(ph-.22)/.16));a=OFF*t*t*t*(10+t*(-15+6*t));
    fx=14-STRIDE*ph+7-(7*Math.cos(a)+3*Math.sin(a));fy=3*Math.cos(a)-7*Math.sin(a);
   }else{fx=air(K,FX,ph,-STRIDE,-STRIDE);fy=air(K,FY,ph,0,-60);a=air(K,FA,ph,0,0);}
   x[foot]=fx;y[foot]=fy;feet[leg]=a;
   double dx=fx-x[0],dy=fy-y[0],d=Math.max(.001,Math.hypot(dx,dy));
   double bend=Math.sqrt(Math.max(0,24.5*24.5-d*d*.25));
   x[foot-1]=x[0]+dx*.5-dy/d*bend;y[foot-1]=y[0]+dy*.5+dx/d*bend;
  }
  for(int arm=0;arm<2;arm++){
   double ph=wrap(c+arm*.5),a=Math.toRadians(loop(AP,AV,ph)),flex=Math.toRadians(80+6*Math.sin(ph*2*Math.PI-.6));
   int elbow=arm==0?3:5,hand=elbow+1;
   double sx=x[1]+(arm==0?-1:1.5),sy=y[1]+(arm==0?-.7:.3);
   x[elbow]=sx+Math.sin(a)*13;y[elbow]=sy-Math.cos(a)*13;
   x[hand]=x[elbow]+Math.sin(a+flex)*12;y[hand]=y[elbow]-Math.cos(a+flex)*12;
  }
 }
 private static double hermite(double a,double b,double da,double db,double h,double u){
  return (2*u*u*u-3*u*u+1)*a+(u*u*u-2*u*u+u)*h*da+(-2*u*u*u+3*u*u)*b+(u*u*u-u*u)*h*db;
 }
 private static double loop(double[] k,double[] v,double time){
  double t=wrap(time);int n=k.length-1,i=0;while(i<n-1&&t>=k[i+1])i++;
  double h=k[i+1]-k[i];return hermite(v[i],v[i+1],loopSlope(k,v,i),loopSlope(k,v,i+1),h,(t-k[i])/h);
 }
 private static double loopSlope(double[] k,double[] v,int j){
  int n=k.length-1,b=j==0?n-1:j-1,a=j==n?1:j+1;
  return (v[a]-v[b])/((j==n?k[a]+1:k[a])-(j==0?k[b]-1:k[b]));
 }
 private static double air(double[] k,double[] v,double t,double first,double last){
  int i=0;while(i<k.length-2&&t>=k[i+1])i++;
  double h=k[i+1]-k[i],da=i==0?first:(v[i+1]-v[i-1])/(k[i+1]-k[i-1]);
  int j=i+1;double db=j==k.length-1?last:(v[j+1]-v[j-1])/(k[j+1]-k[j-1]);
  return hermite(v[i],v[j],da,db,h,Math.max(0,Math.min(1,(t-k[i])/h)));
 }
}
