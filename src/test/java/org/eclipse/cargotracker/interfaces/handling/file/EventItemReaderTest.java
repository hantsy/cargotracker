package org.eclipse.cargotracker.interfaces.handling.file;

import jakarta.batch.operations.JobOperator;
import jakarta.batch.runtime.JobExecution;
import jakarta.batch.runtime.JobInstance;
import jakarta.batch.runtime.context.JobContext;
import org.eclipse.cargotracker.domain.model.handling.HandlingEvent;
import org.eclipse.cargotracker.interfaces.handling.HandlingEventRegistrationAttempt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventItemReaderTest {
    @Mock
    JobContext context;
    @Mock
    JobOperator jobs;
    @InjectMocks
    EventItemReader reader;

    @Test
    void keepsOriginalsAtEofAndResumesOnlyTheFailedJobsInputs(@TempDir Path root) throws Exception {
        var uploads = Files.createDirectory(root.resolve("uploads"));
        var archive = root.resolve("archive");
        var properties = new Properties();
        properties.setProperty("upload_directory", uploads.toString());
        properties.setProperty("archive_directory", archive.toString());
        when(context.getProperties()).thenReturn(properties);
        var instance = mock(JobInstance.class);
        var execution = mock(JobExecution.class);
        when(execution.getCreateTime()).thenReturn(new Date(100));
        when(context.getInstanceId()).thenReturn(1L);
        when(context.getExecutionId()).thenReturn(10L, 11L);
        when(jobs.getJobInstance(10L)).thenReturn(instance);
        when(jobs.getJobInstance(11L)).thenReturn(instance);
        when(jobs.getJobExecutions(instance)).thenReturn(List.of(execution));

        var source = uploads.resolve("reports.csv");
        var rows = List.of("2/22/2021 1:00 PM,ABC123,,USNYC,RECEIVE", "2/22/2021 2:00 PM,ABC123,0200T,USNYC,LOAD");
        Files.write(source, rows);
        reader.open(null);
        var first = reader.readItem();
        var second = reader.readItem();
        assertThat(reader.readItem()).isNull();
        assertThat(source).doesNotExist();
        assertThat(EventItemReader.claimUploads(uploads, archive.resolve("other-job"))).isEmpty();

        // The first chunk failed after EOF. A new upload with the same name is a separate input.
        Files.writeString(source, "2/22/2021 3:00 PM,XYZ987,,USNYC,RECEIVE");
        reader.open(null);
        var replay = (HandlingEventRegistrationAttempt) reader.readItem();
        assertThat(replay).usingRecursiveComparison().ignoringFields("registrationTime").isEqualTo(first);
        var checkpoint = reader.checkpointInfo();
        reader.close();

        // With a committed checkpoint the first row must not be emitted again.
        reader.open(checkpoint);
        assertThat(reader.readItem()).usingRecursiveComparison().ignoringFields("registrationTime").isEqualTo(second);
        assertThat(reader.readItem()).isNull();
        assertThat(source).exists();
    }

    @Test
    void acceptsVoyagesOnlyForLoadAndUnload() {
        var load = EventItemReader.parseLine("2/22/2021 2:00 PM,ABC123,0200T,USNYC,LOAD");
        assertThat(load.completionTime()).isEqualTo(LocalDateTime.of(2021, 2, 22, 14, 0));
        assertThat(load.voyageNumber().number()).isEqualTo("0200T");

        var received = EventItemReader.parseLine("2/22/2021 1:0 PM,ABC123,,USNYC,RECEIVE");
        assertThat(received.type()).isEqualTo(HandlingEvent.Type.RECEIVE);
        assertThat(received.voyageNumber()).isNull();
    }

    @Test
    void malformedRowsAreSkippableAndPreserveTheRejectedInput() {
        for (String row : List.of(
                "invalid,data,line",
                "2/30/2021 2:00 PM,ABC123,0200T,USNYC,LOAD",
                "2/22/2021 2:00 PM, ,0200T,USNYC,LOAD",
                "2/22/2021 2:00 PM,ABC123,,USNYC,LOAD",
                "2/22/2021 2:00 PM,ABC123,  ,USNYC,UNLOAD",
                "2/22/2021 2:00 PM,ABC123,0200T,USNYC,CLAIM",
                "2/22/2021 2:00 PM,ABC123,,00123,RECEIVE",
                "2/22/2021 2:00 PM,ABC123,,USNYC,OTHER",
                "2/22/2021 2:00 PM,ABC123,,USNYC,RECEIVE,")) {
            assertThatThrownBy(() -> EventItemReader.parseLine(row))
                    .as(row)
                    .isInstanceOfSatisfying(EventLineParseException.class,
                            error -> assertThat(error.getLine()).isEqualTo(row));
        }
    }
}
