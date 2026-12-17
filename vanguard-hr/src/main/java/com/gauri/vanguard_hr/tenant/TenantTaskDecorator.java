package com.gauri.vanguard_hr.tenant;

import org.springframework.core.task.TaskDecorator;

/** Copies the current organization onto the worker thread, and always clears it afterwards. */
public class TenantTaskDecorator implements TaskDecorator {

    @Override
    public Runnable decorate(Runnable runnable) {
        Long organizationId = TenantContext.get(); // read on the submitting thread
        return () -> {
            try {
                if (organizationId != null) {
                    TenantContext.set(organizationId);
                }
                runnable.run();
            } finally {
                TenantContext.clear();
            }
        };
    }
}