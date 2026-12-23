package com.jc.hub.model;
import java.util.*;
/** Six-by-six sliding-car puzzle. Only the red car can leave through the right exit. */
public final class GaragePuzzle {
 public static final class Car { public int row,col; public final int length;public final boolean horizontal;
  public Car(int r,int c,int len,boolean h){row=r;col=c;length=len;horizontal=h;}
 }
 public final List<Car> cars=new ArrayList<>();public int moves=0; public boolean won=false;
 public GaragePuzzle(int level){
  cars.add(new Car(2,0,2,true)); cars.add(new Car(0,2,3,false));
  cars.add(new Car(3,3,2,true));cars.add(new Car(4,0,3,true));
  if(level%3>=1)cars.add(new Car(0,4,2,false));
  if(level%3==2)cars.add(new Car(5,3,2,true));
 }
 public boolean move(int index,int delta){
  if(won||index<0||index>=cars.size()||delta==0||Math.abs(delta)>6)return false;
  Car c=cars.get(index);int step=Integer.signum(delta);
  for(int n=1;n<=Math.abs(delta);n++){
   int r=c.row+(c.horizontal?0:n*step),co=c.col+(c.horizontal?n*step:0);
   if(index==0&&co+c.length>6){
    if(co!=5)return false;
    // First validate all in-board cells, then allow the red car across the exit.
   }else if(r<0||co<0||r+(c.horizontal?1:c.length)>6||co+(c.horizontal?c.length:1)>6)return false;
   for(int k=0;k<c.length;k++){
    int rr=r+(c.horizontal?0:k),cc=co+(c.horizontal?k:0);
    for(int j=0;j<cars.size();j++)if(j!=index){Car o=cars.get(j);for(int q=0;q<o.length;q++)
     if(rr==o.row+(o.horizontal?0:q)&&cc==o.col+(o.horizontal?q:0))return false;}
   }
  }
  if(c.horizontal)c.col+=delta;else c.row+=delta;moves++;if(index==0&&c.col==5)won=true;return true;
 }
 public String encode(){StringBuilder b=new StringBuilder();for(Car c:cars)b.append(c.row).append(',').append(c.col).append(';');return b.toString();}
 public void restore(String state,int count){String before=encode();try{String[] a=state.split(";");if(a.length!=cars.size())return;
   for(int i=0;i<a.length;i++){String[] p=a[i].split(",");Car c=cars.get(i);int r=Integer.parseInt(p[0]),co=Integer.parseInt(p[1]);if(r<0||co<0||r+(c.horizontal?1:c.length)>6||co+(c.horizontal?c.length:1)>6)throw new IllegalArgumentException();c.row=r;c.col=co;}
   Set<Integer> used=new HashSet<>();for(Car c:cars)for(int j=0;j<c.length;j++)if(!used.add((c.row+(c.horizontal?0:j))*6+c.col+(c.horizontal?j:0)))throw new IllegalArgumentException();moves=Math.max(0,count);
  }catch(Exception e){String[] a=before.split(";");for(int i=0;i<a.length;i++){String[] p=a[i].split(",");cars.get(i).row=Integer.parseInt(p[0]);cars.get(i).col=Integer.parseInt(p[1]);}}
 }
}
