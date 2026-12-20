package org.eclipse.cargotracker.interfaces.handling.file;

import jakarta.batch.operations.JobOperator;
import jakarta.batch.operations.NoSuchJobException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UploadDirectoryScannerTest {
    private static final String JOB = "EventFilesProcessorJob";

    @Mock
    JobOperator jobs;
    @InjectMocks
    UploadDirectoryScanner scanner;

    @Test
    void skipsAnActiveJobAndResumesOnTheNextIdleScan() {
        when(jobs.getRunningExecutions(JOB)).thenReturn(List.of(42L)).thenReturn(List.of());
        scanner.processFiles();
        verify(jobs, never()).start(JOB, null);
        scanner.processFiles();
        verify(jobs).start(JOB, null);
    }

    @Test
    void startsTheFirstJobInAnEmptyRepository() {
        when(jobs.getRunningExecutions(JOB)).thenThrow(NoSuchJobException.class);
        scanner.processFiles();
        verify(jobs).start(JOB, null);
    }
}
