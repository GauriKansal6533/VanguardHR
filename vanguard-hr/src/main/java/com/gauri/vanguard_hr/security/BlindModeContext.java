package com.gauri.vanguard_hr.security;

/** Whether the signed in user has blind mode on, for the request being handled. Always cleared afterwards. */
public final class BlindModeContext {

    private static final ThreadLocal<Boolean> BLIND = new ThreadLocal<>();

    private BlindModeContext() {
    }

    public static void set(boolean blind) {
        BLIND.set(blind);
    }

    public static boolean isBlind() {
        return Boolean.TRUE.equals(BLIND.get());
    }

    public static void clear() {
        BLIND.remove();
    }
}