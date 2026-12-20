package org.eclipse.cargotracker.interfaces.handling.file;

import jakarta.batch.api.chunk.AbstractItemReader;
import jakarta.batch.operations.JobOperator;
import jakarta.batch.runtime.context.JobContext;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.eclipse.cargotracker.interfaces.handling.HandlingEventRegistrationAttempt;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

@Dependent
@Named("EventItemReader")
public class EventItemReader extends AbstractItemReader {

    private static final Logger LOGGER = Logger.getLogger(EventItemReader.class.getName());
    @Inject
    private JobContext jobContext;
    @Inject
    private JobOperator jobOperator;

    private EventFilesCheckpoint checkpoint;
    private BufferedReader currentReader;

    @Override
    public void open(Serializable checkpoint) throws Exception {
        if (checkpoint == null) {
            this.checkpoint = new EventFilesCheckpoint();
            var properties = jobContext.getProperties();
            Path uploads = Path.of(properties.getProperty("upload_directory"));
            Path archive = Path.of(properties.getProperty("archive_directory"));
            // A restart before the first commit has no checkpoint but retains the job instance.
            var instance = jobOperator.getJobInstance(jobContext.getExecutionId());
            long created = jobOperator.getJobExecutions(instance).stream()
                    .mapToLong(execution -> execution.getCreateTime().getTime()).min().orElseThrow();
            Path inputs = archive.resolve("inputs-" + jobContext.getInstanceId() + "-" + created);
            this.checkpoint.setPaths(claimUploads(uploads, inputs));
        } else {
            LOGGER.log(Level.INFO, "Starting from previous checkpoint");
            this.checkpoint = (EventFilesCheckpoint) checkpoint;
        }

        Path file = this.checkpoint.currentFile();

        if (file == null) {
            LOGGER.log(Level.INFO, "No files to process");
            currentReader = null;
        } else {
            currentReader = Files.newBufferedReader(file);
            LOGGER.log(Level.INFO, "Processing file: {0}", file);
            long linesToSkip = this.checkpoint.getLineIndex();
            for (long i = 0; i < linesToSkip; i++) {
                currentReader.readLine();
            }
        }
    }

    static List<Path> claimUploads(Path uploads, Path inputs) throws IOException {
        if (!Files.exists(inputs)) {
            Files.createDirectories(uploads);
            for (Path upload : regularFiles(uploads)) {
                Files.createDirectories(inputs);
                try {
                    Files.move(upload, inputs.resolve(upload.getFileName()), StandardCopyOption.ATOMIC_MOVE);
                } catch (NoSuchFileException claimedElsewhere) {
                    // A concurrent job may have moved the same file after we listed it.
                    if (Files.exists(upload)) {
                        throw claimedElsewhere;
                    }
                }
            }
        }
        return Files.exists(inputs) ? regularFiles(inputs) : List.of();
    }

    private static List<Path> regularFiles(Path directory) throws IOException {
        try (var stream = Files.list(directory)) {
            return stream.filter(file -> Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)).sorted().toList();
        }
    }

    @Override
    public Object readItem() throws Exception {
        while (currentReader != null) {
            String line = currentReader.readLine();

            if (line != null) {
                this.checkpoint.setLineIndex(this.checkpoint.getLineIndex() + 1);
                return parseLine(line);
            }
            close();
            Path nextFile = this.checkpoint.nextFile();
            if (nextFile != null) {
                currentReader = Files.newBufferedReader(nextFile);
            }
        }
        return null;
    }

    @Override
    public void close() throws IOException {
        if (currentReader != null) {
            currentReader.close();
            currentReader = null;
        }
    }

    static HandlingEventRegistrationAttempt parseLine(String line) {
        String[] result = line.split(",", -1);

        if (result.length != 5) {
            throw new EventLineParseException("Wrong number of data elements", line);
        }

        try {
            return HandlingEventRegistrationAttempt.parse(result[0], result[1], result[2], result[3], result[4]);
        } catch (IllegalArgumentException | DateTimeParseException e) {
            throw new EventLineParseException("Invalid handling event: " + e.getMessage(), e, line);
        }
    }

    @Override
    public Serializable checkpointInfo() throws Exception {
        return this.checkpoint;
    }
}
