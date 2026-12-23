package com.jc.hub.model;

import java.util.*;

/** Water enters a child only after its parent's outgoing half-pipe has filled. */
public final class PipeFlowPlan {
 public final boolean[] reachable;
 public final int[] incoming;
 public final long[] starts;
 public final float[] initial;
 public final long duration;
 public static final long ROTATE_MS=150,CELL_MS=180;
 public PipeFlowPlan(int size,int[] cells,int[] oldCells,float[] oldFill){
  if(cells.length!=size*size)throw new IllegalArgumentException();
  int count=cells.length;reachable=new boolean[count];incoming=new int[count];Arrays.fill(incoming,-1);starts=new long[count];Arrays.fill(starts,-1);initial=new float[count];
  boolean[] keep=new boolean[count];long[] ready=new long[count];ArrayDeque<Integer> q=new ArrayDeque<>();reachable[0]=true;keep[0]=true;initial[0]=1;starts[0]=0;q.add(0);long end=CELL_MS;
  while(!q.isEmpty()){
   int c=q.remove();for(int d=0;d<4;d++){
    int x=c%size+Pipes.DX[d],y=c/size+Pipes.DY[d];if(x<0||x>=size||y<0||y>=size)continue;int n=y*size+x;
    if(reachable[n]||(cells[c]&(1<<d))==0||(cells[n]&(1<<((d+2)%4)))==0)continue;
    reachable[n]=true;incoming[n]=(d+2)%4;keep[n]=keep[c]&&oldCells.length==count&&oldFill.length==count&&cells[n]==oldCells[n]&&oldFill[n]>=.999f;
    if(keep[n]){initial[n]=1;starts[n]=0;ready[n]=0;}else{starts[n]=Math.max(ROTATE_MS,ready[c]);ready[n]=starts[n]+CELL_MS;end=Math.max(end,ready[n]);}
    q.add(n);
   }
  }
  for(int i=0;i<count;i++)if(!reachable[i]&&oldFill.length==count)initial[i]=Math.max(0,Math.min(1,oldFill[i]));
  duration=end;
 }
 public float fill(int cell,long elapsed){
  if(!reachable[cell])return initial[cell]*(1-Math.min(1,Math.max(0,elapsed)/(float)CELL_MS));
  if(initial[cell]>=1)return 1;
  return Math.max(0,Math.min(1,(elapsed-starts[cell])/(float)CELL_MS));
 }
}
