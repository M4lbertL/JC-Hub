package com.jc.hub.model;

/** Constant-speed segments, with a short lift/restart scheduled inside the same gesture packet. */
public final class SmoothMotion {
    private SmoothMotion() {}
    public static final long CHUNK_MS = 800;
    public static final long RESET_GAP_MS = 1;
    public static final class Plan {
        public final float firstX, firstY, nextX, nextY;
        public final long firstMs, nextMs;
        public final boolean reset;
        private Plan(float x,float y,long ms,boolean reset,float nx,float ny,long nms) {
            firstX=x;firstY=y;firstMs=ms;this.reset=reset;nextX=nx;nextY=ny;nextMs=nms;
        }
    }
    public static Plan plan(float x,float y,float startX,float startY,float endX,float endY,double pixelsPerSecond) {
        double length=Math.hypot(endX-startX,endY-startY);
        if(!Double.isFinite(pixelsPerSecond)||pixelsPerSecond<=0||!Double.isFinite(length)||length<=0)
            throw new IllegalArgumentException("A nonempty lane and positive finite speed are required");
        double remaining=Math.hypot(endX-x,endY-y);
        double chunkDistance=pixelsPerSecond*CHUNK_MS/1000d;
        if(remaining>chunkDistance) {
            double t=chunkDistance/remaining;
            return new Plan((float)(x+(endX-x)*t),(float)(y+(endY-y)*t),CHUNK_MS,false,0,0,0);
        }
        // Never stretch the last few pixels over a full fixed-duration chunk.
        long finishMs=Math.max(1L,Math.round(remaining*1000d/pixelsPerSecond));
        double nextDistance=Math.min(length*.5,pixelsPerSecond*.4);
        double fraction=nextDistance/length;
        return new Plan(endX,endY,finishMs,true,(float)(startX+(endX-startX)*fraction),
                (float)(startY+(endY-startY)*fraction),Math.max(1L,Math.round(nextDistance*1000d/pixelsPerSecond)));
    }
}
