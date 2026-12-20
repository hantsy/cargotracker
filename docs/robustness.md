# Cargo Tracker: reliability priorities

The example intentionally demonstrates several Jakarta EE integration styles. Keep those boundaries:
the booking facade and public adapter can share display rules without making the domain depend on Faces.
The following changes need deployment or business decisions beyond dead-code removal.

## 1. Separate the demo from persistent deployments

[`SampleDataGenerator`](../src/main/java/org/eclipse/cargotracker/application/util/SampleDataGenerator.java)
clears the database on every startup. The application and several tests use the same
[`DatabaseSetup`](../src/main/java/org/eclipse/cargotracker/infrastructure/persistence/DatabaseSetup.java),
and [test persistence](../src/test/resources/test-persistence.xml) requests `drop-and-create`.

Before retaining real bookings, make destructive seeding an explicit demo profile. Give integration
tests an isolated database, supply the application data source through the server, and use versioned
schema migrations. Verify that a booking survives a restart and a separate integration test run.

## 2. Make event processing safe to retry

[`EventItemReader`](../src/main/java/org/eclipse/cargotracker/interfaces/handling/file/EventItemReader.java)
claims inputs by atomic rename into the job's archive directory. To recover after failure, restart
the failed execution with Jakarta Batch rather than uploading the file again. Keep the batch
repository and original files together until recovery is complete. The per-chunk output CSV and
failure log are not transactional and can contain repeated entries after a rollback.

Checkpoint recovery does not deduplicate independent requests. Define a stable source report ID
with the companion clients, carry it through JMS and enforce uniqueness in the same transaction
that stores the handling event. Don't infer identity from the payload: two real events can share
the same minute. Test retrying a POST after a lost response and redelivering a JMS message.

Accepted registrations have no application-level expiry. Before exposing the endpoint outside
the demo, authenticate callers, apply per-client rate limits and configure broker storage quotas
and backpressure for the registration queue. Monitor queue depth, oldest message age and disk use.
Test a consumer outage at the quota: new submissions must not receive a success response if the
broker refuses them. Set a retention policy for successfully processed file archives as well.

[`DefaultCargoInspectionService`](../src/main/java/org/eclipse/cargotracker/application/internal/DefaultCargoInspectionService.java)
publishes notifications based on the current state, even when that state hasn't changed. Send arrival
and misdirection notifications on transitions, and publish immutable tracking updates after commit so
WebSocket/SSE clients don't reload before the data is visible. Test repeated inspection and rollback.

## 3. Define ordering and rerouting rules

[`HandlingHistory`](../src/main/java/org/eclipse/cargotracker/domain/model/handling/HandlingHistory.java)
deduplicates through a hash set and sorts only by completion time. Reports can have the same minute.
Agree on a tie-breaker (for example, source sequence) and persist it. Verify that reversed input order
produces the same delivery state.

[`DeliveryFactory`](../src/main/java/org/eclipse/cargotracker/domain/model/cargo/DeliveryFactory.java)
checks the last event against the new itinerary. An off-route unload at the new starting port can
therefore keep cargo marked misdirected. Model which event starts a replacement plan, preserving the
original booking origin. In [the lifecycle test](../src/test/java/org/eclipse/cargotracker/scenario/CargoLifecycleScenarioIT.java),
assert the expected Tokyo load after reassignment and again after reprocessing the same history.

## 4. Bound routing failures and persistence work

The [pathfinder](../src/main/java/org/eclipse/pathfinder/api/GraphTraversalService.java) generates
random candidates. Keep it as a demo implementation. For real routing, use timetable-backed candidates,
set connect/read timeouts on the [HTTP client](../src/main/java/org/eclipse/cargotracker/infrastructure/routing/client/GraphTraversalResourceClient.java),
and distinguish an unavailable service from a valid empty result. The booking service rechecks
the selected route against the current specification, but another transaction can still commit
a conflicting change between that check and the write.

[`JpaCargoRepository.store`](../src/main/java/org/eclipse/cargotracker/infrastructure/persistence/jpa/JpaCargoRepository.java)
deletes all unowned legs on every save as a provider workaround. Test concurrent route replacements
under EclipseLink and Hibernate before replacing this with deletion scoped to the previous itinerary.
Add optimistic locking to detect a stale booking edit racing with delivery inspection.
