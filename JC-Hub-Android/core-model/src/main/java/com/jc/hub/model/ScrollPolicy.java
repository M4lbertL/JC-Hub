package com.jc.hub.model;
import java.util.Locale;
public final class ScrollPolicy {
    private ScrollPolicy() {}
    public static boolean excluded(String pkg,String hubPackage) {
        if(pkg==null||pkg.isEmpty()||pkg.equals(hubPackage)) return true;
        String p=pkg.toLowerCase(Locale.ROOT);
        return p.equals("android")||p.contains("launcher")||p.startsWith("com.google.android.permission")
            ||p.contains("packageinstaller")||p.contains("permissioncontroller")||p.contains("systemui")
            ||p.contains("settings")||p.equals("com.android.vending")||p.contains("authenticator")
            ||p.contains("password")||p.contains("bitwarden")||p.contains("lastpass")
            ||p.contains("onepassword")||p.contains("keepass")||p.contains("authfw")||p.contains("samsungpass");
    }
    public static boolean mayScroll(String hub,String target,String foreground,boolean locked,boolean interactive) {
        return !locked&&interactive&&!excluded(target,hub)&&target.equals(foreground);
    }
    public static long intervalMs(int stepsPerMinute) {
        if(stepsPerMinute<10) throw new IllegalArgumentException("Rate must be at least 10");
        return Math.max(1L,60000L/stepsPerMinute);
    }
    /** Direction describes content scrolling, opposite the finger's path. */
    public static float[] path(String direction) {
        return switch(direction) {
            case "Up" -> new float[]{.5f,.28f,.5f,.72f};
            case "Down" -> new float[]{.5f,.72f,.5f,.28f};
            case "Left" -> new float[]{.28f,.5f,.72f,.5f};
            case "Right" -> new float[]{.72f,.5f,.28f,.5f};
            default -> throw new IllegalArgumentException("Unknown direction");
        };
    }
}
