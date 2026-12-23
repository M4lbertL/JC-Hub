package com.jc.hub.model;
import org.junit.Test;
import static org.junit.Assert.*;
public class ScrollPolicyTest {
    @Test public void onlyExplicitTargetInUnlockedInteractiveForegroundCanScroll() {
        String hub="com.jc.hub",target="org.example.reader";
        assertTrue(ScrollPolicy.mayScroll(hub,target,target,false,true));
        assertTrue(ScrollPolicy.mayScroll(hub,"com.android.chrome","com.android.chrome",false,true));
        assertFalse(ScrollPolicy.mayScroll(hub,target,hub,false,true));
        assertFalse(ScrollPolicy.mayScroll(hub,target,"com.android.settings",false,true));
        assertFalse(ScrollPolicy.mayScroll(hub,target,target,true,true));
        assertFalse(ScrollPolicy.mayScroll(hub,target,target,false,false));
        for(String blocked:new String[]{hub,"android","com.android.packageinstaller","com.google.android.permissioncontroller",
            "com.samsung.android.packageinstaller","com.android.vending","com.example.authenticator","com.x.passwords","com.x.bitwarden"}) {
            assertTrue(blocked,ScrollPolicy.excluded(blocked,hub));
            assertFalse(ScrollPolicy.mayScroll(hub,blocked,blocked,false,true));
        }
    }
    @Test public void directionsAreBoundedAndRatesValidated() {
        for(String direction:new String[]{"Up","Down","Left","Right"})
            for(float n:ScrollPolicy.path(direction)) assertTrue(n>=.28f&&n<=.72f);
        assertEquals(120L,ScrollPolicy.intervalMs(500));assertEquals(1L,ScrollPolicy.intervalMs(Integer.MAX_VALUE));
        assertEquals(6000L,ScrollPolicy.intervalMs(10));assertEquals(500L,ScrollPolicy.intervalMs(120));
        try {ScrollPolicy.intervalMs(0);fail();} catch(IllegalArgumentException expected) {}
        try {ScrollPolicy.path("Diagonal");fail();} catch(IllegalArgumentException expected) {}
    }
}
