package org.eclipse.cargotracker.interfaces.handling.file;

import jakarta.batch.operations.JobOperator;
import jakarta.batch.operations.NoSuchJobException;
import jakarta.enterprise.concurrent.Asynchronous;
import jakarta.enterprise.concurrent.Schedule;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.Startup;
import jakarta.inject.Inject;

/**
 * Periodically scans a certain directory for files and attempts to parse handling event
 * registrations from the contents by calling a batch job.
 */
@ApplicationScoped
public class UploadDirectoryScanner {
    private static final String JOB_NAME = "EventFilesProcessorJob";

    @Inject
    private JobOperator jobOperator;

    public void init(@Observes Startup startup) {
        // The concurrency schedule requires a manual call to start up scheduled task.
        this.processFiles();
    }

    // see: https://github.com/jakartaee/concurrency/issues/624
    // The @Asynchronous(runAt...) not started automatically when the bean is initialized.
    @Asynchronous(runAt = @Schedule(cron = "*/2 * * * *"))
    public synchronized void processFiles() {
        try {
            if (!jobOperator.getRunningExecutions(JOB_NAME).isEmpty()) {
                return;
            }
        } catch (NoSuchJobException firstRun) {
            // The batch repository may not know this job until its first execution.
        }
        jobOperator.start(JOB_NAME, null);
    }
}
