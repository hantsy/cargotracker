package org.eclipse.cargotracker.interfaces.handling.rest;

import jakarta.inject.Inject;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.ClientBuilder;
import jakarta.ws.rs.client.Entity;
import jakarta.ws.rs.client.WebTarget;
import jakarta.ws.rs.core.Response;
import org.eclipse.cargotracker.application.ApplicationEvents;
import org.eclipse.cargotracker.application.util.DateUtil;
import org.eclipse.cargotracker.domain.model.cargo.TrackingId;
import org.eclipse.cargotracker.domain.model.handling.HandlingEvent.Type;
import org.eclipse.cargotracker.domain.model.location.SampleLocations;
import org.eclipse.cargotracker.domain.model.voyage.SampleVoyages;
import org.eclipse.cargotracker.interfaces.RestActivator;
import org.eclipse.cargotracker.interfaces.handling.ApplicationEventsStub;
import org.eclipse.cargotracker.interfaces.handling.HandlingEventRegistrationAttempt;
import org.jboss.arquillian.container.test.api.Deployment;
import org.jboss.arquillian.junit5.container.annotation.ArquillianTest;
import org.jboss.arquillian.test.api.ArquillianResource;
import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.spec.WebArchive;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.time.LocalDateTime;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.cargotracker.Deployments.addApplicationBase;
import static org.eclipse.cargotracker.Deployments.addDomainModels;
import static org.eclipse.cargotracker.Deployments.addExtraJars;
import static org.eclipse.cargotracker.Deployments.addInfraBase;

@ArquillianTest
public class HandlingReportServiceIT {

    private static final Logger LOGGER =
            Logger.getLogger(HandlingReportServiceIT.class.getName());
    @ArquillianResource
    URL base;
    @Inject
    ApplicationEventsStub applicationEventsStub;
    private Client client;

    @Deployment()
    public static WebArchive createDeployment() {

        WebArchive war = ShrinkWrap.create(WebArchive.class, "test-HandlingReportServiceIT.war");

        addExtraJars(war);
        addDomainModels(war);
        addInfraBase(war);
        addApplicationBase(war);
        war.addClass(HandlingReportService.class)
                .addClass(HandlingReport.class)
                .addClass(ApplicationEventsStub.class)
                .addClass(ApplicationEvents.class)
                .addClass(HandlingEventRegistrationAttempt.class)
                // rest config.
                .addClass(RestActivator.class)
                // add samples.
                .addClass(SampleLocations.class)
                .addClass(SampleVoyages.class)
                .addAsResource("test-jboss-logging.properties", "jboss-logging.properties")
                // add web xml
                .addAsWebInfResource("test-web.xml", "web.xml")
                // add Wildfly specific deployment descriptor
                .addAsWebInfResource(
                        "test-jboss-deployment-structure.xml", "jboss-deployment-structure.xml");

        LOGGER.log(Level.INFO, "War deployment: {0}", war.toString(true));

        return war;
    }

    @BeforeEach
    public void setup() {
        this.client = ClientBuilder.newClient();
        applicationEventsStub.clear();
    }

    @AfterEach
    public void teardown() {
        if (this.client != null) {
            this.client.close();
        }
    }

    @Test
    public void invalidReportsAreRejectedBeforePublication() {
        var target = client.target(base.toExternalForm()).path("rest/handling/reports");
        var time = "2/22/2021 2:00 PM";
        for (var report : List.of(
                new HandlingReport("2/30/2021 2:00 PM", "A001", "RECEIVE", "USNYC", null),
                new HandlingReport(time, "A001", "OTHER", "USNYC", null),
                new HandlingReport(time, "A001", "CLAIM", "00123", null),
                new HandlingReport(time, "A001", "LOAD", "USNYC", null),
                new HandlingReport(time, "A001", "RECEIVE", "USNYC", "0200T"))) {
            try (Response response = target.request().post(Entity.json(report))) {
                assertThat(response.getStatus()).as(report.toString()).isEqualTo(400);
            }
        }
        assertThat(applicationEventsStub.getAttempts()).isEmpty();
    }

    @Test
    public void submitReport() throws MalformedURLException {
        HandlingReport report = new HandlingReport(
                DateUtil.toString(LocalDateTime.now()),
                "A001",
                "LOAD",
                SampleLocations.HONGKONG.getUnLocode().unlocode(),
                SampleVoyages.HONGKONG_TO_NEW_YORK.getVoyageNumber().number()
        );

        final WebTarget postReportTarget =
                client.target(URI.create(base + "rest/handling/reports").toURL().toExternalForm());

        // Response is an autocloseable resource.
        try (final Response postReportResponse = postReportTarget.request().post(Entity.json(report))) {
            assertThat(postReportResponse.getStatus()).isEqualTo(202);
            LOGGER.log(
                    Level.INFO,
                    "response of POST rest/handling/reports: {0}",
                    postReportResponse.getEntity().toString());

            assertThat(applicationEventsStub.getAttempts()).isNotEmpty();
            var attempt = applicationEventsStub.getAttempts().getFirst();

            assertThat(attempt.trackingId()).isEqualTo(new TrackingId("A001"));
            assertThat(attempt.type()).isEqualTo(Type.LOAD);
            assertThat(attempt.voyageNumber()).isEqualTo(SampleVoyages.HONGKONG_TO_NEW_YORK.getVoyageNumber());
        }
    }
}
