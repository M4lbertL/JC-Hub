package com.jc.hub.model;

import java.util.*;

/** Fixed, reproducible puzzles. Targets describe the canonical solution, not a proof of minimum. */
public final class PipeCampaign {
 public static final int COUNT=60;
 public static final String[] WORLDS={"The Workshop","Bubble Works","Skyline Factory"};
 public static Level level(int index){return new Level(index);}
 public static final class Level {
  public final int index,size,world,goal,target;
  public final long seed;
  private final int[] start,solution;
  private Level(int index){
   if(index<0||index>=COUNT)throw new IllegalArgumentException("Unknown level");
   this.index=index;world=index/20;size=index<5?3:index<20?4:index<35?5:6;seed=0x50495045L+index*7919L;
   solution=new Pipes(size,seed).solution();start=solution.clone();Random rng=new Random(seed^0xCAFE123L);
   if(index==0){for(int i:new int[]{0,4,8})start[i]=Pipes.rotate(start[i]);}
   else {
    int changed=index<5?3+index:start.length;
    List<Integer> cells=new ArrayList<>();for(int i=0;i<start.length;i++)cells.add(i);Collections.shuffle(cells,rng);
    for(int j=0;j<changed;j++){int c=cells.get(j);int n=1+rng.nextInt(3);while(n-->0)start[c]=Pipes.rotate(start[c]);}
   }
   if(all(Pipes.connected(size,start)))start[0]=Pipes.rotate(start[0]);
   int total=0;for(int i=0;i<start.length;i++)total+=rotations(start[i],solution[i]);target=total;
   int[] distance=distances(size,solution);int far=0;for(int i=1;i<distance.length;i++)if(distance[i]>distance[far])far=i;goal=far;
  }
  public int[] initial(){return start.clone();}
  public int[] solution(){return solution.clone();}
  public int rating(int moves,int hints){return Math.min(hints>0?2:3,moves<=target?3:moves<=target+size*2?2:1);}
 }
 public static int rotations(int from,int to){for(int n=0;n<4;n++){if(from==to)return n;from=Pipes.rotate(from);}throw new IllegalArgumentException("Pipe shape changed");}
 public static boolean all(boolean[] a){for(boolean b:a)if(!b)return false;return true;}
 public static int[] distances(int size,int[] cells){
  int[] out=new int[cells.length];Arrays.fill(out,-1);out[0]=0;ArrayDeque<Integer> q=new ArrayDeque<>();q.add(0);
  while(!q.isEmpty()){int c=q.remove();for(int d=0;d<4;d++){int x=c%size+Pipes.DX[d],y=c/size+Pipes.DY[d];if(x<0||x>=size||y<0||y>=size)continue;int n=y*size+x;if(out[n]<0&&(cells[c]&(1<<d))!=0&&(cells[n]&(1<<((d+2)%4)))!=0){out[n]=out[c]+1;q.add(n);}}}
  return out;
 }
}
