package com.jc.hub.model;

import java.util.*;

/** Immutable play session; undo restores a turn but never refunds a used hint. */
public final class PipeRun {
 public final int level,moves,hints;
 public final long seconds;
 private final int[] turns;
 private final List<int[]> history;
 private PipeRun(int level,int[] turns,int moves,int hints,long seconds,List<int[]> history){
  int count=PipeCampaign.level(level).size;count*=count;
  if(turns.length!=count||moves<0||moves>1000000||hints<0||hints>3||seconds<0||seconds>31536000||history.size()>128)throw new IllegalArgumentException("Invalid saved run");
  for(int n:turns)if(n<0||n>1000000)throw new IllegalArgumentException("Invalid turn count");
  this.level=level;this.turns=turns.clone();this.moves=moves;this.hints=hints;this.seconds=seconds;this.history=new ArrayList<>();
  int[] remaining=turns.clone();for(int i=history.size()-1;i>=0;i--){int[] h=history.get(i);if(h.length!=2||h[0]<0||h[0]>=count||h[1]<1||h[1]>3||remaining[h[0]]<h[1])throw new IllegalArgumentException("Invalid undo history");remaining[h[0]]-=h[1];}
  for(int[] h:history)this.history.add(h.clone());
 }
 public static PipeRun fresh(int level){int size=PipeCampaign.level(level).size;return new PipeRun(level,new int[size*size],0,0,0,Collections.emptyList());}
 public static PipeRun restore(int level,int[] turns,int moves,int hints,long seconds,List<int[]> history){return new PipeRun(level,turns,moves,hints,seconds,history);}
 public int[] turns(){return turns.clone();}
 public List<int[]> history(){List<int[]> copy=new ArrayList<>();for(int[] h:history)copy.add(h.clone());return copy;}
 public int[] cells(){int[] masks=PipeCampaign.level(level).initial();for(int i=0;i<masks.length;i++)for(int n=turns[i]%4;n>0;n--)masks[i]=Pipes.rotate(masks[i]);return masks;}
 public boolean solved(){PipeCampaign.Level l=PipeCampaign.level(level);return PipeCampaign.all(Pipes.connected(l.size,cells()));}
 public boolean canUndo(){return !history.isEmpty()&&!solved();}
 private PipeRun apply(int cell,int steps,int hintCount){
  if(cell<0||cell>=turns.length)throw new IllegalArgumentException("Unknown tile");
  if(solved()||moves>999990||turns[cell]>999990)return this;
  int[] next=turns.clone();next[cell]+=steps;List<int[]> h=history();h.add(new int[]{cell,steps});while(h.size()>128)h.remove(0);
  return new PipeRun(level,next,moves+steps,hintCount,seconds,h);
 }
 public PipeRun rotate(int cell){return apply(cell,1,hints);}
 public int hintCell(){int[] a=cells(),b=PipeCampaign.level(level).solution();for(int i=0;i<a.length;i++)if(a[i]!=b[i])return i;return -1;}
 public PipeRun hint(){if(solved()||hints>=3)return this;int c=hintCell();if(c<0)return this;return apply(c,PipeCampaign.rotations(cells()[c],PipeCampaign.level(level).solution()[c]),hints+1);}
 public PipeRun undo(){if(!canUndo())return this;List<int[]> h=history();int[] last=h.remove(h.size()-1);int[] next=turns.clone();next[last[0]]-=last[1];return new PipeRun(level,next,Math.max(0,moves-last[1]),hints,seconds,h);}
 public PipeRun tick(){return solved()?this:new PipeRun(level,turns,moves,hints,Math.min(31536000,seconds+1),history);}
 public int stars(){return solved()?PipeCampaign.level(level).rating(moves,hints):0;}
}
