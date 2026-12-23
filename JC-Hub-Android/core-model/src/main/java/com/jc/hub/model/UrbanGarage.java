package com.jc.hub.model;

import java.util.*;

/** Deterministic six-lane sliding puzzle; a slide of any distance counts as one move. */
public final class UrbanGarage {
 public static final String[] DISTRICTS={"Workshop Row","Harbor Freight","Neon Heights"};
 public static final String[] CARS={"Pulse","Slide","Vanta","Retro","Yard Tractor","Strike","Apex","Road Tractor","Eclipse","Prism","Track","Muscle","Formula","Vector","Endurance","Deck Trailer","Night Van","Box Trailer","Freight Box","Long Deck"};
 public static final int[] LENGTHS={2,2,2,2,2,2,2,2,2,2,2,2,3,3,3,3,3,3,4,4};
 public static final int[] UNLOCK={0,0,2,0,4,0,8,12,20,28,16,6,30,36,40,10,14,18,24,45};
 public static final class Piece {
  public final int lane,length; public final boolean horizontal;
  public Piece(int lane,int length,boolean horizontal){this.lane=lane;this.length=length;this.horizontal=horizontal;}
 }
 public static final class Level {
  public final int index,par;public final Piece[] pieces;public final int[] initial;public final String solution;public final Obstacle[] obstacles;public final long fixedMask;
  public Level(int index,String layout,int par,String solution){
   this(index,layout,par,solution,"");
  }
  public Level(int index,String layout,int par,String solution,String fixed){
   this.index=index;this.par=par;this.solution=solution;String[] a=layout.split(";");pieces=new Piece[a.length];initial=new int[a.length];
   for(int i=0;i<a.length;i++){String v=a[i];pieces[i]=new Piece(v.charAt(1)-'0',v.charAt(2)-'0',v.charAt(0)=='H');initial[i]=v.charAt(3)-'0';}
   String[] f=fixed.isEmpty()?new String[0]:fixed.split(";");obstacles=new Obstacle[f.length];long mask=0;
   for(int i=0;i<f.length;i++){String v=f[i];Obstacle o=new Obstacle(v.charAt(0)-'0',v.charAt(1)-'0',v.charAt(2)-'0',v.charAt(3)-'0',v.charAt(4)-'0');if(o.row<0||o.col<0||o.width<1||o.height<1||o.col+o.width>6||o.row+o.height>6||o.type<0||o.type>5)throw new IllegalArgumentException("Invalid fixed object");obstacles[i]=o;for(int r=o.row;r<o.row+o.height;r++)for(int c=o.col;c<o.col+o.width;c++){long b=1L<<(r*6+c);if((mask&b)!=0)throw new IllegalArgumentException("Fixed overlap");mask|=b;}}
   fixedMask=mask;
  }
  public String layout(){StringBuilder b=new StringBuilder();for(int i=0;i<pieces.length;i++){Piece p=pieces[i];if(i>0)b.append(';');b.append(p.horizontal?'H':'V').append(p.lane).append(p.length).append(initial[i]);}return b.toString();}
  public String identity(){return layout()+"|"+fixedMask;}
 }
 public static final class Obstacle {public final int row,col,width,height,type;public Obstacle(int r,int c,int w,int h,int t){row=r;col=c;width=w;height=h;type=t;}}
 public static final class Move {public final int car,delta;public Move(int car,int delta){this.car=car;this.delta=delta;}}
 public static final class Snapshot {public final int[] positions;public final int moves;public Snapshot(int[] p,int m){positions=p.clone();moves=m;}}
 public final Level level;public int[] positions;public int moves;public boolean won,assisted;
 public final List<Snapshot> undo=new ArrayList<>();
 public UrbanGarage(Level level){this.level=level;positions=level.initial.clone();}
 public int row(int i){return level.pieces[i].horizontal?level.pieces[i].lane:positions[i];}
 public int col(int i){return level.pieces[i].horizontal?positions[i]:level.pieces[i].lane;}
 public static long encode(int[] p){long s=0;for(int i=0;i<p.length;i++)s|=(long)p[i]<<(i*3);return s;}
 public static int[] decode(long state,int n){int[] a=new int[n];for(int i=0;i<n;i++)a[i]=(int)(state>>>(i*3)&7);return a;}
 private static long cells(Piece p,int pos){long m=0;for(int j=0;j<p.length;j++){int r=p.horizontal?p.lane:pos+j,c=p.horizontal?pos+j:p.lane;if(c<6)m|=1L<<(r*6+c);}return m;}
 public static boolean valid(Level l,int[] p,boolean allowWin){
  if(p==null||p.length!=l.pieces.length||p.length<1||p.length>16)return false;long used=l.fixedMask;
  for(int i=0;i<p.length;i++){Piece q=l.pieces[i];if(q.lane<0||q.lane>5||q.length<2||q.length>4||p[i]<0||p[i]+q.length>6&&!(allowWin&&i==0&&p[i]==exit(l)))return false;long m=cells(q,p[i]);if((used&m)!=0)return false;used|=m;}
  Piece hero=l.pieces[0];return hero.horizontal&&hero.lane==2&&hero.length>=2&&hero.length<=4;
 }
 private static boolean legal(Level l,int[] p,int car,int delta){
  if(car<0||car>=p.length||delta==0||Math.abs(delta)>5)return false;Piece q=l.pieces[car];long occupied=l.fixedMask;for(int i=0;i<p.length;i++)if(i!=car)occupied|=cells(l.pieces[i],p[i]);
  int sign=Integer.signum(delta);for(int d=sign;Math.abs(d)<=Math.abs(delta);d+=sign){int pos=p[car]+d;if(pos<0||pos+q.length>6&&!(car==0&&pos==exit(l)))return false;if((cells(q,pos)&occupied)!=0)return false;}return true;
 }
 public int limit(int car,int direction){if(won||car<0||car>=positions.length)return 0;int d=direction<0?-1:1,n=0;for(int j=1;j<=5;j++){if(!legal(level,positions,car,j*d))break;n=j*d;}return n;}
 public boolean move(int car,int delta){
  if(won||!legal(level,positions,car,delta))return false;
  undo.add(new Snapshot(positions,moves));if(undo.size()>200)undo.remove(0);positions[car]+=delta;moves++;won=positions[0]==exit(level);return true;
 }
 public boolean undo(){if(undo.isEmpty())return false;Snapshot v=undo.remove(undo.size()-1);positions=v.positions.clone();moves=v.moves;won=false;return true;}
 public boolean restore(int[] state,int count,boolean hinted){if(count<0||count>100000||!valid(level,state,false))return false;positions=state.clone();moves=count;assisted=hinted;won=false;undo.clear();return true;}
 /** Live bolt forecast and final rating use the same size-specific shortest path. */
 public int rating(){return moves<=level.par+2?3:moves<=level.par+5?2:1;}
 public int stars(){return won?rating():0;}
 public static int exit(Level l){return 7-l.pieces[0].length;}
 public static int vehicleLength(int id){return LENGTHS[Math.floorMod(id,20)];}
 public int design(int car,int player){int required=level.pieces[car].length;if(car==0&&vehicleLength(player)==required)return Math.floorMod(player,20);int seed=level.index*7+car*5+level.index/15*3;return required==4?18+Math.floorMod(seed,2):required==3?12+Math.floorMod(seed,6):Math.floorMod(seed,12);}
 public List<Move> hint(){return solve(level,positions.clone(),250000);}
 public static List<Move> solve(Level l,int[] start,int cap){
  if(!valid(l,start,false))return Collections.emptyList();long first=encode(start);
  ArrayDeque<Long> queue=new ArrayDeque<>();HashMap<Long,Long> parents=new HashMap<>();HashMap<Long,Move> via=new HashMap<>();parents.put(first,first);queue.add(first);
  while(!queue.isEmpty()&&parents.size()<cap&&!Thread.currentThread().isInterrupted()){
   long state=queue.remove();int[] p=decode(state,start.length);
   // The complete clear-lane exit is one gesture, even when the hero starts far left.
   if(legal(l,p,0,exit(l)-p[0])){ArrayList<Move> result=new ArrayList<>();result.add(new Move(0,exit(l)-p[0]));long s=state;while(s!=first){result.add(via.get(s));s=parents.get(s);}Collections.reverse(result);return result;}
   for(int i=0;i<p.length;i++)for(int sign:new int[]{-1,1})for(int n=1;n<=5;n++){
    int d=sign*n;if(!legal(l,p,i,d))break;if(i==0&&p[0]+d==exit(l))break;
    p[i]+=d;long next=encode(p);p[i]-=d;
    if(!parents.containsKey(next)){parents.put(next,state);via.put(next,new Move(i,d));queue.add(next);}
   }
  }return Collections.emptyList();
 }
}
