package com.jc.hub.model;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class ArtifactPolicyTest {
    @Test public void packageAndSignerMustBothMatch() {
        List<String> trusted=List.of("sha256-a");
        assertTrue(ArtifactPolicy.trusted("com.jc.games.pocketpipes","com.jc.games.pocketpipes",trusted,trusted));
        assertFalse(ArtifactPolicy.trusted("com.jc.games.pocketpipes","evil.package",trusted,trusted));
        assertFalse(ArtifactPolicy.trusted("expected","expected",trusted,List.of("sha256-b")));
        assertFalse(ArtifactPolicy.trusted("expected","expected",trusted,List.of()));
        assertFalse(ArtifactPolicy.trusted("expected","expected",List.of(),List.of()));
        assertFalse(ArtifactPolicy.trusted("expected","expected",trusted,List.of("sha256-a","extra")));
    }
    @Test public void sdkAndVersionAreChecked() {
        assertNull(ArtifactPolicy.incompatibility(28,36,2,1));
        assertNull(ArtifactPolicy.incompatibility(28,28,1,1));
        assertNotNull(ArtifactPolicy.incompatibility(37,36,2,1));
        assertNotNull(ArtifactPolicy.incompatibility(28,36,1,2));
    }
    @Test public void openingInstallerNeverConfirmsSuccessAndCancelledUpdatesKeepOldVersion() {
        assertEquals("Installed package version confirmed",ArtifactPolicy.installationResult(2L,2,false));
        assertEquals("Update not confirmed • previous version remains installed",ArtifactPolicy.installationResult(1L,2,true));
        assertEquals("Installation cancelled or not completed",ArtifactPolicy.installationResult(null,2,true));
        assertEquals("Installer returned; installation not confirmed",ArtifactPolicy.installationResult(null,2,false));
    }
}
