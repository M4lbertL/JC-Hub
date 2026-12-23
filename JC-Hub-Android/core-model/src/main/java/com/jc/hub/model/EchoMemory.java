package com.jc.hub.model;
import java.util.*;
/** Watch a connected path, then repeat its exact tile order. */
public final class EchoMemory {
 public final int round; public final int[] path;public int progress=0;public boolean failed=false,won=false;
 public EchoMemory(int round){this.round=Math.max(1,Math.min(10,round));List<Integer> p=new ArrayList<>();
  // Snake prefixes become longer each round without repeated tiles.
  int[] snake={12,8,9,13,14,10,6,5,4,0,1,2,3,7,11,15};
  for(int i=0;i<Math.min(16,3+this.round);i++)p.add(snake[i]);path=p.stream().mapToInt(i->i).toArray();}
 public void tap(int tile){if(failed||won)return;if(tile!=path[progress])failed=true;else if(++progress==path.length)won=true;}
}
