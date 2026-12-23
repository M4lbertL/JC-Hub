package com.jc.hub.model;

import java.util.*;

/** Bit masks N=1 E=2 S=4 W=8. Generator creates a spanning tree, then rotates it. */
public final class Pipes {
    public static final int[] DX={0,1,0,-1}, DY={-1,0,1,0};
    public final int size;
    private final int[] solution, tiles;
    public Pipes(int size, long seed) {
        if(size<2 || size>8) throw new IllegalArgumentException("Size must be 2..8");
        this.size=size;
        solution=new int[size*size];
        Random random=new Random(seed);
        boolean[] seen=new boolean[solution.length];
        carve(0,seen,random);
        tiles=solution.clone();
        for(int i=0;i<tiles.length;i++) for(int r=random.nextInt(4);r>0;r--) tiles[i]=rotate(tiles[i]);
        if(isSolved()) tiles[0]=rotate(tiles[0]);
    }
    private void carve(int cell, boolean[] seen, Random random) {
        seen[cell]=true;
        List<Integer> dirs=new ArrayList<>(Arrays.asList(0,1,2,3));
        Collections.shuffle(dirs,random);
        for(int d:dirs) {
            int x=cell%size+DX[d],y=cell/size+DY[d];
            if(x<0||y<0||x>=size||y>=size) continue;
            int next=y*size+x;
            if(!seen[next]) {
                solution[cell]|=1<<d;
                solution[next]|=1<<((d+2)%4);
                carve(next,seen,random);
            }
        }
    }
    public static int rotate(int mask) { return ((mask<<1)&15)|(mask>>3); }
    public int tile(int cell) { return tiles[cell]; }
    public int[] snapshot() { return tiles.clone(); }
    public int[] solution() { return solution.clone(); }
    public void turn(int cell) { tiles[cell]=rotate(tiles[cell]); }
    public boolean[] powered() { return connected(size,tiles); }
    public boolean isSolved() {
        for(boolean b:powered()) if(!b) return false;
        return true;
    }
    public static boolean[] connected(int size,int[] masks) {
        if(masks.length!=size*size) throw new IllegalArgumentException();
        boolean[] seen=new boolean[masks.length];
        ArrayDeque<Integer> q=new ArrayDeque<>();q.add(0);seen[0]=true;
        while(!q.isEmpty()) {
            int c=q.remove();
            for(int d=0;d<4;d++) {
                int x=c%size+DX[d], y=c/size+DY[d];
                if(x<0||y<0||x>=size||y>=size) continue;
                int n=y*size+x;
                if(!seen[n]&&(masks[c]&(1<<d))!=0&&(masks[n]&(1<<((d+2)%4)))!=0) {
                    seen[n]=true;q.add(n);
                }
            }
        }
        return seen;
    }
}
