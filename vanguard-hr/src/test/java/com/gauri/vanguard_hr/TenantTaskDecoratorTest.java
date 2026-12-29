
package com.gauri.vanguard_hr;

import com.gauri.vanguard_hr.tenant.TenantContext;
import com.gauri.vanguard_hr.tenant.TenantTaskDecorator;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

class TenantTaskDecoratorTest {

    private final TenantTaskDecorator decorator = new TenantTaskDecorator();

    @AfterEach
    void cleanUp() {
        TenantContext.clear();
    }

    @Test
    void propagatesSubmittingThreadTenantToWorkerThread() {

        Long organizationId = 101L;
        AtomicReference<Long> workerTenant = new AtomicReference<>();

        TenantContext.set(organizationId);

        Runnable decorated = decorator.decorate(
                () -> workerTenant.set(TenantContext.get())
        );

        // Simulate execution on a separate worker thread.
        TenantContext.clear();
        decorated.run();

        assertEquals(
                organizationId,
                workerTenant.get(),
                "The worker must receive the submitting thread's tenant."
        );

        assertNull(
                TenantContext.get(),
                "The worker thread must have its tenant context cleared after execution."
        );
    }
    @Test
void propagatesTenantToRealWorkerThreadAndClearsItAfterExecution() throws Exception {

    ExecutorService executor = Executors.newSingleThreadExecutor();

    try {
        AtomicReference<Long> workerTenant = new AtomicReference<>();

        TenantContext.set(303L);

        Future<?> firstTask = executor.submit(
                decorator.decorate(
                        () -> workerTenant.set(TenantContext.get())
                )
        );

        // Clear the submitting thread immediately after submission.
        TenantContext.clear();

        firstTask.get();

        assertEquals(
                303L,
                workerTenant.get(),
                "The actual worker thread must receive the submitted tenant."
        );

        // Reuse the same worker thread for a second task.
        Future<Long> secondTask = executor.submit(
                () -> TenantContext.get()
        );

        assertNull(
                secondTask.get(),
                "A reused worker thread must not retain the previous tenant."
        );

    } finally {
        TenantContext.clear();
        executor.shutdownNow();
    }
}

    @Test
    void clearsWorkerContextWhenTaskThrowsException() {

        TenantContext.set(202L);

        Runnable decorated = decorator.decorate(() -> {
            throw new IllegalStateException("Simulated task failure");
        });

        TenantContext.clear();

        assertThrows(
                IllegalStateException.class,
                decorated::run
        );

        assertNull(
                TenantContext.get(),
                "Tenant context must be cleared even when the task fails."
        );
    }

    @Test
    void doesNotPropagateTenantWhenSubmittingThreadHasNoTenant() {

        TenantContext.clear();

        AtomicReference<Long> workerTenant = new AtomicReference<>();

        Runnable decorated = decorator.decorate(
                () -> workerTenant.set(TenantContext.get())
        );

        decorated.run();

        assertNull(
                workerTenant.get(),
                "A task submitted without a tenant must not inherit another tenant."
        );

        assertNull(TenantContext.get());
    }
}
