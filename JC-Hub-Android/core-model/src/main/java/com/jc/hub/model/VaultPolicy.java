package com.jc.hub.model;
/** Policy specification only; no real vault or biometric implementation yet. */
public final class VaultPolicy {
    public enum Action { COPY, REVEAL, EDIT }
    public enum Requirement { UNLOCK_VAULT, MASTER_PASSWORD, ALLOW }
    public static Requirement requirement(boolean unlocked, Action action) {
        if(!unlocked) return Requirement.UNLOCK_VAULT;
        return action==Action.COPY ? Requirement.ALLOW : Requirement.MASTER_PASSWORD;
    }
}
