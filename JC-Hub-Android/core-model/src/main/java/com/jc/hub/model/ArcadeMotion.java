package com.jc.hub.model;

/** Fixed-step, asset-free movement shared by three explicitly labelled prototypes. */
public final class ArcadeMotion {
 public final String mode;
 public double x=90,y=0,vy=0,angle=0,charge=0,time=0;
 public boolean held=false,air=false,slide=false,failed=false,won=false;
 public int score=0,landings=0;
 private double slideLeft=0; private int platform=0;
 public ArcadeMotion(String mode){this.mode=mode;}
 public void press(){if(failed||won)return;held=true;}
 public void release(){if(failed||won)return;if(mode.equals("flipdistrict")&&!air&&held){vy=380+120*charge;air=true;}held=false;}
 public void jump(){if(!failed&&!won&&!air){vy=430;air=true;slide=false;slideLeft=0;}}
 public void duck(){if(!failed&&!won&&!air){slide=true;slideLeft=.65;}}
 public void cancelInput(){held=false;charge=0;slide=false;slideLeft=0;}
 public void step(double dt){
  if(failed||won||dt<=0||dt>.05)return;
  time+=dt;double oldY=y,oldX=x;
  if(mode.equals("flipdistrict")){
   if(!air){if(held)charge=Math.min(1,charge+dt/1.1);return;}
   x+=(180+50*charge)*dt;if(held)angle+=480*dt;
   vy-=900*dt;y+=vy*dt;
   if(oldY>=0&&y<=0&&vy<0){
    int p=(int)Math.floor(x/235);boolean supported=x-p*235<=170;
    double upright=Math.abs(((angle+180)%360)-180);
    if(!supported||upright>32){failed=true;return;}
    y=0;vy=0;air=false;held=false;charge=0;angle=0;
    if(p>platform){platform=p;landings++;score+=100+(upright<12?50:0);if(landings>=5)won=true;}
   }
  }else{
   x+=(170+Math.min(70,time*1.5))*dt;
   slideLeft=Math.max(0,slideLeft-dt);slide=slideLeft>0;
   if(air){vy-=1000*dt;y+=vy*dt;if(y<=0){y=0;vy=0;air=false;}}
   for(int i=Math.max(0,(int)(oldX/300)-1);i<=(int)(x/300)+1;i++){
    double ox=420+i*300;
    if(mode.equals("rooftoprush")){
     // A roof is absent over each gap. Walking or descending into it fails.
     if(x+10>ox&&x-10<ox+70&&y<4){failed=true;break;}
    }else{
     // Alternating floor crates and low beams distinguish jump from slide.
     if(x+12>ox&&x-12<ox+32){
      if(i%2==0 ? y<43 : (!slide&&y<66)||y>3){failed=true;break;}
     }
    }
   }
   score=(int)((x-90)/10);if(x>=3090&&!failed)won=true;
  }
 }
}
