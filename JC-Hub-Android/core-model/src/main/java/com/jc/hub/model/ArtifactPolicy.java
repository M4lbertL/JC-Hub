package com.jc.hub.model;
import java.util.*;
/** Fail closed: expected package and hub signing identity must both match. */
public final class ArtifactPolicy {
    private ArtifactPolicy() {}
    public static boolean trusted(String expectedPackage,String actualPackage,List<String> expectedSigners,List<String> actualSigners) {
        if(!Objects.equals(expectedPackage,actualPackage)||expectedSigners.isEmpty()||actualSigners.isEmpty()) return false;
        return new HashSet<>(expectedSigners).equals(new HashSet<>(actualSigners));
    }
    public static String incompatibility(int minimumSdk,int deviceSdk,long version,long installedVersion) {
        if(minimumSdk>deviceSdk) return "APK requires a newer Android version";
        if(version<installedVersion) return "Downgrades are not supported";
        return null;
    }
    public static String installationResult(Long installedVersion,long requestedVersion,boolean cancelled) {
        if(installedVersion!=null && installedVersion>=requestedVersion) return "Installed package version confirmed";
        if(installedVersion!=null) return "Update not confirmed • previous version remains installed";
        return cancelled ? "Installation cancelled or not completed" : "Installer returned; installation not confirmed";
    }
}
