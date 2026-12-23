package com.jc.hub.model;
import java.util.*;

/** Hand-authored rooftop stunt runs. Momentum, body shape and actual limb contact decide the landing. */
public final class NeonRun {
 public static final int LEVELS=36;public static final double GRAVITY=430,LAUNCH_SPEED=390,RUN_SPEED=150;
 public static final String[] TRICKS={"BACK TUCK","PIKE","LAYOUT","BARREL ROLL","DOUBLE BACKFLIP"};
 private static final String[] OLD_NAMES={"First Flight","Open Rooftops","Pike Workshop","Window Weave","Barrel Workshop","Low Clearance","Layout Workshop","Skyline Style","Double Workshop","Big Air Avenue","Mixed Heights","District Finale"};
 private static final String[] OLD_GOALS={"Learn the default hold tuck","Reach the finish","Learn the forward swipe","Pass staggered windows","Learn the back swipe","Thread low tunnels","Learn the up swipe","Optional layout style bonuses","Learn the down swipe","Optional double-flip bonuses","Combine clearance and style","Reach the district beacon"};
 public static final String[] DISTRICTS={"Construction Quarter","Rooftop Utilities","Neon District"};
 public static final String[] NAMES=new String[LEVELS],GOALS=new String[LEVELS];
 static {String[][] locations={
  {"Scaffold Yard","Brickworks","Blue Tarp Row","Steelwork Alley","Tower Works","Canopy Crossing","Concrete Heights","Renovation Row","Crane Avenue","Night Shift","Cross-brace Heights","Topping Out"},
  {"Boiler House","Copper Row","Service Court","Duct Junction","Tank Terrace","Ventilation Works","Workshop Mile","Antenna Row","Pipeworks","Pump House","Service Skyline","Utility Beacon"},
  {"Cinema Row","Late Night Cafe","Marquee Mile","Sign Alley","Music Rooms","Neon Canopy","Art Deco Heights","After Hours","Billboard Avenue","Rooftop Encore","Skyline Circuit","Neon Beacon"}};
  for(int i=0;i<LEVELS;i++){NAMES[i]=locations[i/12][i%12];GOALS[i]=i<12?OLD_GOALS[i]:"Reach the "+DISTRICTS[i/12]+" beacon";}
 }
 public int district(){return level/12;}
 public int localLevel(){return level%12;}
 public int buildingVariant(int roof){return Math.floorMod(localLevel()+roof*3+district(),4);}
 public static int lessonShape(int level){return level==0?0:level==2?1:level==4?3:level==6?2:level==8?4:-1;}
 public static int lessonLevel(int shape){return shape==1?2:shape==3?4:shape==2?6:shape==4?8:0;}
 public static int unlockedMaskForLevel(int l){int m=1;for(int s=1;s<5;s++)if(l>=lessonLevel(s))m|=1<<s;return m;}
 public enum Phase { READY,APPROACH,AIR,LAND,WALK,CRASH,FAIL,COMPLETE }
 public static final class Roof {
  public final double left,width,baseHeight,baseTarget,baseZone;public double height,target,zone;
  public final boolean shortRun;public final boolean branch;public final int baseFlips;public int required;
  Roof(double l,double w,double h,double targetOffset,double zone,int flips,boolean branch){left=l;width=w;shortRun=w<320;baseHeight=h;baseTarget=l+targetOffset;height=h;target=baseTarget;this.zone=zone;baseZone=zone;this.baseFlips=flips;required=flips;this.branch=branch;}
  public double right(){return left+width;}
 }
 public static final class Obstacle {public final double left,right,bottom,top;public final int jump,kind;Obstacle(double l,double b,double r,double t,int j){this(l,b,r,t,j,0);}Obstacle(double l,double b,double r,double t,int j,int k){left=l;bottom=b;right=r;top=t;jump=j;kind=k;}}
 public final int level;public final List<Roof> roofs;public final List<Obstacle> obstacles;public final NeonBody body=new NeonBody();
 public double x,y,vy,vx,angle,omega,charge,tuck,seconds=0,phaseTime=0,airTime=0,aimAngle=66,runDistance=0,barrelSpin=0;public int flightTrick=-1;private boolean freshAirTouch=false;
 public boolean flow=false,shuffle=false;public int equipped=31,unlockedShapes=1;private int preparedRoof=-1;
 public boolean held=false;public int roof=0,score=0,perfects=0,flips=0,attempts=0,combo=0,event=0,shape=0,styleLandings=0,doubles=0,usedShapes=0,choices=0;
 public String feedback="Run, aim, swipe, open";public Phase phase=Phase.READY;
 private final NeonBody previous=new NeonBody();private double momentum=510;
 // Local joint snapshots blend animation states without delaying root movement or collision tests.
 private final double[] poseFromX=new double[11],poseFromY=new double[11];
 private final double[] poseFromFeet=new double[2];
 private double poseAge=1,poseDuration=0,poseFromAngle=0;
 private void beginPoseBlend(double duration,double nextX,double nextY){
  for(int i=0;i<11;i++){poseFromX[i]=body.x[i]-nextX;poseFromY[i]=body.y[i]-nextY;}
  System.arraycopy(body.footAngle,0,poseFromFeet,0,2);
  poseAge=0;poseDuration=duration;poseFromAngle=angle;
 }
 private void blendBody(){
  if(poseAge>=poseDuration||poseDuration<=0)return;
  double t=Math.max(0,Math.min(1,poseAge/poseDuration));t=t*t*(3-2*t);
  for(int i=0;i<2;i++){double d=body.footAngle[i]-poseFromFeet[i];d=Math.atan2(Math.sin(d),Math.cos(d));body.footAngle[i]=poseFromFeet[i]+d*t;}
  double a=phase==Phase.AIR?Math.toRadians(angle-poseFromAngle):0,co=Math.cos(a),si=Math.sin(a);
  for(int i=0;i<11;i++){
   double dx=poseFromX[i],dy=poseFromY[i]-38;
   double ax=x+dx*co-dy*si,ay=y+38+dx*si+dy*co;
   body.x[i]=ax+(body.x[i]-ax)*t;body.y[i]=ay+(body.y[i]-ay)*t;
  }
 }
 private int savedScore,savedPerfects,savedFlips,savedStyle,savedDoubles,savedShapes;
 public NeonRun(int level){
  if(level<0||level>=LEVELS)throw new IllegalArgumentException("Unknown stunt route");this.level=level;int route=level%12,area=level/12;
  // Each route is authored as gap/height pairs. Roomy roofs allow a full approach; only the finale contains a marked chain roof.
  double[][] gaps={{105,117,109,121},{120,135,110,140},{112,130,120,140},{115,125,135,120,145},{110,130,115,140},{125,135,120,145},{110,120,135,125,140},{125,130,115,145,130},{115,125,130,145},{125,140,120,150,130},{115,130,120,140,135},{115,130,120,135,125,145}};
  double[][] heights={{0,-12,-25,-15},{-10,-25,0,-30},{-30,-65,-20,-55},{-10,-32,-25,-45,-25},{-20,-50,-25,-60},{-20,-40,-35,-55},{-12,-45,-25,-60,-35},{-40,-90,-45,-100,-60},{-130,-190,-155,-225},{-100,-175,-130,-220,-170},{-20,-50,-30,-75,-45},{-25,-60,-35,-90,-50,-110}};
  List<Roof> list=new ArrayList<>();list.add(new Roof(0,500,0,100,46,0,false));List<Obstacle> obs=new ArrayList<>();
  for(int i=0;i<gaps[route].length;i++){
   Roof prev=list.get(list.size()-1);double width=route==11&&i==2?270:500+(i%2)*30+(area==0?0:((route+i*3+area)%4)*28);Roof next=new Roof(prev.right()+gaps[route][i]+(area==0?0:((route+i+area)%3-1)*6),width,heights[route][i],100,46,0,false);list.add(next);
   double center=(prev.right()+next.left)/2;
   if((route==3&&(i==0||i==3))||(route==10&&i==0)||(route==11&&i==1)){
    addWindow(obs,center,prev.height+30,prev.height+220,i,area);
    if(route==3&&i==3)addWindow(obs,center+42,prev.height+65,prev.height+250,i,area);
   }else if((route==4&&i==2)||(route==5&&(i==0||i==2))||(route==10&&i==2)||(route==11&&i==3)){
    obs.add(new Obstacle(prev.right()+70,prev.height+210,prev.right()+310,prev.height+233,i,2));
    obs.add(new Obstacle(prev.right()+70,-1200,prev.right()+160,prev.height+85,i,2));
   }else if((route==1&&i==2)||(route==3&&i==2)||(route==10&&i==3)||(route==11&&i==4)){
    obs.add(new Obstacle(center-24,-1200,center+24,Math.max(prev.height,next.height)+42,i,0));
   }
  }
  roofs=Collections.unmodifiableList(list);obstacles=Collections.unmodifiableList(obs);x=list.get(0).right()-38;y=0;updateBody();
 }
 private static void addWindow(List<Obstacle> o,double x,double lo,double hi,int jump,int area){o.add(new Obstacle(x-40,-1200,x+40,lo,jump,1));o.add(new Obstacle(x-40,hi,x+40,hi+new int[]{50,125,82}[area],jump,1));}
 public double finishX(){Roof r=roofs.get(jumps());return r.left+Math.min(230,r.width-50);}
 public static double lessonAngle(int s){return new double[]{48.0,48.0,52.0,48.0,48.0}[s];}
 public static double lessonRelease(int s){return new double[]{0.52,0.64,1.3,0.78,0.96}[s];}
 public int jumps(){return roofs.size()-1;}
 public boolean requiresFlip(){return false;}
 public boolean shapeUnlocked(int s){return s>=0&&s<5&&((unlockedShapes|unlockedMaskForLevel(level))&(1<<s))!=0;}
 public void setShape(int s){if((grounded()||phase==Phase.WALK)&&!held&&shapeUnlocked(s)&&(equipped&(1<<s))!=0)shape=s;}
 public String trick(){return TRICKS[Math.max(0,Math.min(4,shape))];}
 public boolean canChoose(){return (phase==Phase.READY||phase==Phase.APPROACH||phase==Phase.WALK)&&!held&&roof<jumps()&&roofs.get(roof+1).branch;}
 public boolean styleLine(){return (choices&(1<<roof))!=0;}
 public void choose(boolean style){if(!canChoose()||(style&&shape==2))return;if(style)choices|=1<<roof;else choices&=~(1<<roof);applyChoices();}
 private void applyChoices(){int mask=0;for(int i=1;i<roofs.size();i++)if(roofs.get(i).branch)mask|=1<<(i-1);choices&=mask;for(int i=1;i<roofs.size();i++){Roof r=roofs.get(i);boolean style=(choices&(1<<(i-1)))!=0&&r.branch;r.height=r.baseHeight-(style?85:0);r.target=r.baseTarget+(style?12:0);r.zone=style?23:r.baseZone;r.required=style?2:r.baseFlips;}}
 public boolean takeoffWindow(){return phase==Phase.APPROACH&&x>=roofs.get(roof).right()-(72-(level%12)*2);}
 public double approachStart(){Roof r=roofs.get(roof);return r.left+Math.min(90,r.width-130);}
 public boolean grounded(){return phase==Phase.READY||phase==Phase.APPROACH;}
 public void aimBy(double screenDelta){if(grounded()&&held&&Double.isFinite(screenDelta))aimAngle=Math.max(30,Math.min(78,aimAngle-screenDelta*.75));}
 public boolean airGesture(int s){
  if(phase!=Phase.AIR||!freshAirTouch)return false;
  if(s<=0||!shapeUnlocked(s)||(equipped&(1<<s))==0){feedback="That special trick is locked or disabled";return false;}
  if(shuffle&&s!=challengeShape){feedback="Shuffle challenge · "+TRICKS[challengeShape];return false;}
  if(flightTrick>0&&s!=flightTrick){feedback="One special per jump · lift to open";return false;}
  beginPoseBlend(.09,x,y);shape=s;flightTrick=s;held=true;freshAirTouch=false;if(momentum==0)momentum=s==4?600:510;else if(s==4)momentum=600;return true;
 }
 private int challengeShape=0;
 public void configure(boolean flow,int equipped,boolean shuffle){
  this.flow=flow;this.equipped=(equipped&31)|1;this.shuffle=shuffle;
  if(phase==Phase.READY&&flow){phase=Phase.APPROACH;x=approachStart();vx=0;phaseTime=0;updateBody();}
  if(phase==Phase.APPROACH&&!flow){phase=Phase.READY;x=roofs.get(roof).right()-38;charge=0;held=false;updateBody();}
  if(phase==Phase.READY||phase==Phase.APPROACH||phase==Phase.WALK)prepareTrick();
 }
 private void prepareTrick(){
  if(preparedRoof==roof&&(equipped&(1<<shape))!=0&&shapeUnlocked(shape))return;preparedRoof=roof;
  List<Integer> available=new ArrayList<>();for(int i=0;i<5;i++)if((equipped&(1<<i))!=0&&shapeUnlocked(i))available.add(i);
  if(shuffle&&!available.isEmpty()){shape=available.get(Math.floorMod(level*11+roof*7+attempts,available.size()));challengeShape=shape;}
  else if(!available.contains(shape))shape=available.isEmpty()?0:available.get(0);
 }
 public void press(){if(grounded())held=true;else if(phase==Phase.AIR){freshAirTouch=true;held=true;if(flightTrick<0){shape=0;flightTrick=0;momentum=510;}}}
 public void release(){
  if(grounded()&&held){beginPoseBlend(.10,x,y);double radians=Math.toRadians(aimAngle);vx=LAUNCH_SPEED*Math.cos(radians);vy=LAUNCH_SPEED*Math.sin(radians);phase=Phase.AIR;phaseTime=0;airTime=0;angle=0;tuck=0;momentum=0;omega=0;barrelSpin=0;shape=0;flightTrick=-1;freshAirTouch=false;feedback="Hold anywhere for tuck · swipe for specials";event++;}
  held=false;freshAirTouch=false;
 }
 public void cancelInput(){held=false;freshAirTouch=false;}
 public double predictedX(double degrees){Roof t=roofs.get(Math.min(roof+1,jumps()));double a=Math.toRadians(Math.max(30,Math.min(78,degrees))),v=LAUNCH_SPEED*Math.sin(a),d=v*v-2*GRAVITY*(t.height-y);return d<0?Double.NaN:x+LAUNCH_SPEED*Math.cos(a)*(v+Math.sqrt(d))/GRAVITY;}
 public double viewWidth(){return Math.max(420,Math.min(780,roofs.get(Math.min(roof+1,jumps())).target-x+160));}
 public double remainingPreviewTime(){double a=Math.toRadians(aimAngle),v=LAUNCH_SPEED*Math.sin(a),h=roofs.get(Math.min(roof+1,jumps())).height;double d=v*v-2*GRAVITY*(h-y);return d<0?1.6:(v+Math.sqrt(d))/GRAVITY;}
 public double remainingAir(){Roof t=roofs.get(Math.min(roof+1,jumps()));double d=vy*vy+2*GRAVITY*Math.max(-1000,y-t.height);return d<0?0:Math.max(0,(vy+Math.sqrt(d))/GRAVITY);}
 private void updateBody(){
  if(phase==Phase.LAND){
   body.poseRunning(x,y,runDistance/NeonSprint.STRIDE,Math.min(1,vx/RUN_SPEED),0);
   double dip=3*Math.sin(Math.PI*Math.min(1,phaseTime/.22));
   for(int i=0;i<=6;i++)body.y[i]-=dip;
   blendBody();return;
  }

  if(phase==Phase.APPROACH||phase==Phase.WALK){body.poseRunning(x,y,runDistance/NeonSprint.STRIDE,Math.min(1,vx/RUN_SPEED),held?.4:0);blendBody();return;}
  double crouch=phase==Phase.READY&&held?5:phase==Phase.LAND?Math.max(0,1-phaseTime/.22)*8:phase==Phase.AIR?5*Math.max(0,1-airTime/.12):0;
  body.pose(x,y,angle,tuck,shape,crouch,0,barrelSpin);blendBody();
 }
 public void step(double dt){
  if(!Double.isFinite(dt)||dt<=0||dt>.05||phase==Phase.FAIL||phase==Phase.COMPLETE)return;if(flow&&takeoffWindow())dt*=.55;seconds+=dt;phaseTime+=dt;poseAge+=dt;
  if(phase==Phase.CRASH){body.step(dt,roofs,obstacles);x=body.x[0];y=body.y[0]-38;if(phaseTime>=2.1)phase=Phase.FAIL;return;}
  if(phase==Phase.APPROACH){
   vx=Math.min(RUN_SPEED,vx+RUN_SPEED*dt*3);double moved=vx*dt;x+=moved;runDistance+=moved;updateBody();
   feedback=shuffle?"SHUFFLE · "+TRICKS[challengeShape]+" · release to jump":takeoffWindow()?"TAKEOFF · drag to aim, release to jump":roofs.get(roof).shortRun?"CHAIN SECTION · short run-up":"NINJA RUN · hold and drag to aim";
   if(x>=roofs.get(roof).right()-6){vy=-25;omega=45;crash("Missed takeoff · release before the edge");}return;
  }
  if(phase==Phase.READY){prepareTrick();updateBody();return;}
  if(phase==Phase.LAND){double moved=Math.min(vx*dt*.7,Math.max(0,roofs.get(roof).right()-38-x));x+=moved;runDistance+=moved;angle*=Math.exp(-dt*17);tuck*=Math.exp(-dt*14);updateBody();if(phaseTime>=.22){beginPoseBlend(.14,x,y);phase=roof==jumps()?Phase.WALK:flow?Phase.APPROACH:Phase.WALK;phaseTime=0;if(phase!=Phase.COMPLETE)prepareTrick();event++;}return;}
  if(phase==Phase.WALK&&roof==jumps()){vx=Math.min(RUN_SPEED,vx+RUN_SPEED*dt*3);double moved=Math.max(0,Math.min(finishX()-x,vx*dt));x+=moved;runDistance+=moved;updateBody();if(x>=finishX()){phase=Phase.COMPLETE;feedback="ROUTE COMPLETE · BEACON REACHED";event++;}return;}
  if(phase==Phase.WALK){double takeoff=roofs.get(roof).right()-38;vx=Math.min(RUN_SPEED,vx+RUN_SPEED*dt*3);double moved=Math.max(0,Math.min(takeoff-x,vx*dt));x+=moved;runDistance+=moved;updateBody();if(x>=takeoff){beginPoseBlend(.12,x,y);phase=Phase.READY;phaseTime=0;angle=0;tuck=0;prepareTrick();feedback="Hold + drag to aim · release to jump";}return;}
  for(int i=0;i<11;i++){previous.x[i]=body.x[i];previous.y[i]=body.y[i];}
  airTime+=dt;double target=held?1:0;tuck+=(target-tuck)*(1-Math.exp(-dt*12));double tuckedI=shape==1?1.15:shape==2?1.95:.85;
  if(shape==3&&flightTrick==3){omega=0;angle+=(90*tuck-angle)*(1-Math.exp(-dt*15));if(held)barrelSpin+=450*dt;}else{omega=momentum/(3.6+(tuckedI-3.6)*tuck);angle+=omega*dt;}vx*=Math.exp(-dt*.008);vy-=GRAVITY*dt;x+=vx*dt;y+=vy*dt;updateBody();
  feedback=(int)(angle/360)+"× "+trick()+" · "+(held?(shape==2?"EXTENDED":shape==1?"PIKED":"TUCKING"):"OPENING");
  for(Obstacle o:obstacles)for(int i=0;i<11;i++)if(touch(i,o.left,o.bottom,o.right,o.top)){crash(o.kind==1?"Hit the window frame":o.kind==2?"Hit the overhang":"Clipped the rooftop sign");return;}
  // Body/head/arm collisions take priority over an artificial angle-only success check.
  for(int i=0;i<11;i++){
   for(int j=0;j<roofs.size();j++){
    Roof r=roofs.get(j);double radius=NeonBody.RADII[i];boolean crossing=previous.y[i]-radius>=r.height-.6&&body.y[i]-radius<=r.height&&body.x[i]>=r.left&&body.x[i]<=r.right()&&body.y[i]<previous.y[i];
    if(crossing){
     if((i==NeonBody.LF||i==NeonBody.RF)&&j==roof+1){land(r);return;}
     crash(i==NeonBody.HEAD?"Head-first landing":i==NeonBody.LF||i==NeonBody.RF?"Return to the next rooftop":"Body hit the roof");return;
    }
    if(body.y[i]>r.height-160&&body.y[i]<r.height-radius&&body.x[i]+radius>r.left&&body.x[i]-radius<r.right()&&previous.x[i]+radius<=r.left){crash("Hit the roof edge");return;}
   }
  }
  if(y<Math.min(roofs.get(roof).height,roofs.get(roof+1).height)-190||x>roofs.get(roof+1).right()+70){crash("Missed the safe rooftop");}
 }
 private boolean touch(int i,double l,double b,double r,double t){double dx=body.x[i]-Math.max(l,Math.min(r,body.x[i])),dy=body.y[i]-Math.max(b,Math.min(t,body.y[i]));return dx*dx+dy*dy<NeonBody.RADII[i]*NeonBody.RADII[i];}
 private void land(Roof r){
  double upright=Math.abs(((angle+180)%360)-180);int turn=shape==3?(int)Math.floor((barrelSpin+30)/360):(int)Math.floor((angle+30)/360);double feet=(body.x[8]+body.x[10])/2;
  if(upright>28){crash("Open earlier · land feet-first");return;}if(tuck>.30){crash("Extend your legs before impact");return;}
  if(body.x[8]<r.left+3||body.x[10]>r.right()-3){crash("Both feet need the rooftop");return;}
  boolean perfect=upright<17&&tuck<.18;
  beginPoseBlend(.14,feet,r.height);roof++;x=feet;y=r.height;vy=0;runDistance=0;vx=Math.min(RUN_SPEED,Math.abs(vx)*.75);held=false;charge=0;momentum=0;omega=0;angle=((angle+180)%360)-180;tuck=0;
  if(perfect){perfects++;combo++;}else combo=0;flips+=turn;if(turn>=2)doubles++;usedShapes|=1<<shape;if((choices&(1<<(roof-1)))!=0)styleLandings++;
  score+=100+Math.min(turn,3)*75+(perfect?75:0)+Math.min(combo,5)*25+(shape==2&&turn>=1?200:0)+(shape==4&&turn>=2?350:0)+(shape==1||shape==3?25:0);bank();phase=Phase.LAND;phaseTime=0;feedback=(perfect?"CLEAN LANDING · ":"SAFE LANDING · ")+turn+"× "+trick()+(combo>1?" · "+combo+" COMBO":"");event++;
 }
 private boolean styleLineAt(int i){return (choices&(1<<i))!=0;}
 private void bank(){savedScore=score;savedPerfects=perfects;savedFlips=flips;savedStyle=styleLandings;savedDoubles=doubles;savedShapes=usedShapes;}
 private void crash(String reason){if(phase==Phase.CRASH||phase==Phase.FAIL)return;phase=Phase.CRASH;phaseTime=0;held=false;feedback=reason;attempts++;combo=0;body.crash(vx,vy,omega);event++;}
 public void retry(){if(phase!=Phase.CRASH&&phase!=Phase.FAIL)return;body.ragdoll=false;poseDuration=0;Roof r=roofs.get(roof);x=flow?approachStart():r.right()-38;y=r.height;vy=0;vx=0;angle=0;tuck=0;omega=0;charge=0;held=false;flightTrick=-1;freshAirTouch=false;phase=flow?Phase.APPROACH:Phase.READY;phaseTime=0;score=savedScore;perfects=savedPerfects;flips=savedFlips;styleLandings=savedStyle;doubles=savedDoubles;usedShapes=savedShapes;feedback="Try opening earlier or later";preparedRoof=-1;prepareTrick();updateBody();event++;}
 public boolean styleGoal(){return Integer.bitCount(usedShapes)>=2||perfects>=Math.ceil(jumps()*.5);}
 public int stars(){if(phase!=Phase.COMPLETE)return 0;return 1+(attempts==0?1:0)+(styleGoal()?1:0);}
 public void restoreCheckpoint(int r,int s,int p,int f,int a,double time){restoreCheckpoint(r,s,p,f,a,time,0,0,0,0,0,0);}
 public void restoreCheckpoint(int r,int s,int p,int f,int a,double time,int shape,int choices,int styles,int doubles,int used,int combo){
  if(r<0||r>jumps()||s<0||s>100000||p<0||p>r||f<0||f>r*5||a<0||a>100000||!Double.isFinite(time)||time<0||styles<0||styles>r||doubles<0||doubles>r)throw new IllegalArgumentException("Invalid stunt checkpoint");
  roof=r;score=s;perfects=p;flips=f;attempts=a;seconds=time;this.shape=shapeUnlocked(shape)?shape:0;this.choices=choices&((1<<jumps())-1);applyChoices();if(this.shape==2&&styleLine())this.shape=0;styleLandings=styles;this.doubles=doubles;usedShapes=used&31;this.combo=Math.max(0,Math.min(r,combo));bank();Roof current=roofs.get(r);x=current.right()-38;y=current.height;phase=r==jumps()?Phase.WALK:Phase.READY;if(r==jumps())x=current.left+90;updateBody();
 }
}
