package org.eclipse.cargotracker.interfaces.handling.file;

import jakarta.inject.Inject;
import org.eclipse.cargotracker.application.ApplicationEvents;
import org.eclipse.cargotracker.application.util.DateUtil;
import org.eclipse.cargotracker.domain.model.cargo.TrackingId;
import org.eclipse.cargotracker.domain.model.handling.HandlingEvent;
import org.eclipse.cargotracker.interfaces.handling.ApplicationEventsStub;
import org.eclipse.cargotracker.interfaces.handling.HandlingEventRegistrationAttempt;
import org.jboss.arquillian.container.test.api.Deployment;
import org.jboss.arquillian.junit5.container.annotation.ArquillianTest;
import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.spec.WebArchive;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

import static java.nio.file.StandardOpenOption.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.eclipse.cargotracker.Deployments.addApplicationBase;
import static org.eclipse.cargotracker.Deployments.addDomainModels;
import static org.eclipse.cargotracker.Deployments.addExtraJars;
import static org.eclipse.cargotracker.Deployments.addInfraBase;

@ArquillianTest
public class EventFilesProcessorJobWithInvalidFileIT {

    private static final Logger LOGGER = Logger.getLogger(EventFilesProcessorJobWithInvalidFileIT.class.getName());

    @Inject
    private ApplicationEventsStub applicationEventsStub;

    private final Path uploadDir = Paths.get("/tmp/uploads");
    private final Path archiveDir = Paths.get("/tmp/archive");
    private final Path failedDir = Paths.get("/tmp/failed");

    @Deployment
    public static WebArchive createDeployment() {
        WebArchive war = ShrinkWrap.create(WebArchive.class, "test-EventFilesProcessorJobWithInvalidFileTest.war");

        addExtraJars(war);
        addDomainModels(war);
        addInfraBase(war);
        addApplicationBase(war);

        war.addClass(EventItemReader.class)
                .addClass(EventItemWriter.class)
                .addClass(EventFilesCheckpoint.class)
                .addClass(EventLineParseException.class)
                .addClass(LineParseExceptionListener.class)
                .addClass(FileProcessorJobListener.class)
                .addClass(EventFilesProcessorJobTrigger.class)
                .addClass(ApplicationEventsStub.class)
                .addClass(ApplicationEvents.class)
                .addClass(HandlingEventRegistrationAttempt.class)
                .addAsResource("META-INF/batch-jobs/EventFilesProcessorJob.xml")
                .addAsResource("test-jboss-logging.properties", "jboss-logging.properties")
                .addAsWebInfResource("test-web.xml", "web.xml")
                .addAsWebInfResource("test-jboss-deployment-structure.xml", "jboss-deployment-structure.xml");

        LOGGER.log(Level.INFO, "War deployment: {0}", war.toString(true));

        return war;
    }

    @BeforeEach
    public void setup() throws IOException {
        if (!Files.exists(uploadDir)) {
            Files.createDirectories(uploadDir);
        }
        if (!Files.exists(archiveDir)) {
            Files.createDirectories(archiveDir);
        }
        if (!Files.exists(failedDir)) {
            Files.createDirectories(failedDir);
        }

        // Clean directories
        cleanDirectory(uploadDir);
        cleanDirectory(archiveDir);
        cleanDirectory(failedDir);

        applicationEventsStub.clear();
    }

    private void cleanDirectory(Path path) throws IOException {
        try (var stream = Files.list(path)) {
            stream.filter(Files::isRegularFile).forEach(p -> {
                try {
                    Files.delete(p);
                } catch (IOException e) {
                    LOGGER.log(Level.WARNING, "Failed to delete file: " + p, e);
                }
            });
        }
    }


    @Test
    public void testProcessInvalidFile() throws Exception {
        String completionTime = DateUtil.toString(LocalDateTime.now());
        List<String> lines = List.of(
                completionTime + ",A001,V001,CNSHA,LOAD",
                completionTime + ",A002,V002,SESTO,RECEIVE",
                completionTime + ",A003,,SESTO,RECEIVE"
        );
        Files.write(uploadDir.resolve("invalid_events.csv"), lines, CREATE, WRITE, APPEND);

        // RECEIVE cannot have a voyage. Record the rejected line and continue.
        await().atMost(60, TimeUnit.SECONDS).untilAsserted(() -> {
            try (var files = Files.list(failedDir)) {
                var rejected = files.toList();
                assertThat(rejected).hasSize(1);
                assertThat(Files.readAllLines(rejected.getFirst())).containsExactly(lines.get(1));
            }
        });

        // The second line is invalid, it will be skipped.
        await().atMost(60, TimeUnit.SECONDS)
                .untilAsserted(() ->
                        assertThat(applicationEventsStub.getAttempts()).hasSize(2)
                );
        HandlingEventRegistrationAttempt attempt = applicationEventsStub.getAttempts().getFirst();
        assertThat(attempt.trackingId()).isEqualTo(new TrackingId("A001"));
        assertThat(attempt.type()).isEqualTo(HandlingEvent.Type.LOAD);

        assertThat(applicationEventsStub.getAttempts().getLast().trackingId()).isEqualTo(new TrackingId("A003"));
    }
}
