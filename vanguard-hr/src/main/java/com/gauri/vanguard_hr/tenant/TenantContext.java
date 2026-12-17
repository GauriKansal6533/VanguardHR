package com.gauri.vanguard_hr.tenant;

import com.gauri.vanguard_hr.exception.UnauthorizedException;

import java.util.function.Supplier;

public final class TenantContext {

    private static final ThreadLocal<Long> CURRENT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void set(Long organizationId) {
        CURRENT.set(organizationId);
    }

    public static Long get() {
        return CURRENT.get();
    }

    public static Long require() {
        Long id = CURRENT.get();
        if (id == null) {
            throw new UnauthorizedException("No organization is bound to this request.");
        }
        return id;
    }

    public static void clear() {
        CURRENT.remove();
    }

    /** Runs an action as the given organization and always restores the previous state. */
    public static <T> T callAs(Long organizationId, Supplier<T> action) {
        Long previous = CURRENT.get();
        CURRENT.set(organizationId);
        try {
            return action.get();
        } finally {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        }
    }

    public static void runAs(Long organizationId, Runnable action) {
        callAs(organizationId, () -> {
            action.run();
            return null;
        });
    }
}