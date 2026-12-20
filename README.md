# Eclipse Cargo Tracker – Applied Domain‑Driven Design Blueprints for Jakarta EE

[![build](https://github.com/hantsy/cargotracker/actions/workflows/build.yml/badge.svg)](https://github.com/hantsy/cargotracker/actions/workflows/build.yml) [![arq-glassfish-managed](https://github.com/hantsy/cargotracker/actions/workflows/arq-glassfish-managed.yml/badge.svg)](https://github.com/hantsy/cargotracker/actions/workflows/arq-glassfish-managed.yml) [![arq-wildfly-managed](https://github.com/hantsy/cargotracker/actions/workflows/arq-wildfly-managed.yml/badge.svg)](https://github.com/hantsy/cargotracker/actions/workflows/arq-wildfly-managed.yml)

[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=hantsy_cargotracker&metric=alert_status)](https://sonarcloud.io/dashboard?id=hantsy_cargotracker) [![Coverage](https://sonarcloud.io/api/project_badges/measure?project=hantsy_cargotracker&metric=coverage)](https://sonarcloud.io/dashboard?id=hantsy_cargotracker)

Eclipse Cargo Tracker is based on the sample application from Eric Evans’ Domain-Driven Design book and demonstrates how
to apply DDD principles in a Jakarta EE context.

> [!WARNING]
> This is my personal fork of [Eclipse EE4J CargoTracker](https://github.com/eclipse-ee4j/cargotracker). I am
> also [a contributor to the CargoTracker project](https://github.com/eclipse-ee4j/cargotracker/graphs/contributors).

> [!NOTE]
> For a detailed introduction to the CargoTracker project, see the upstream
> website: <https://eclipse-ee4j.github.io/cargotracker/>.

This fork adds a number of practical improvements while keeping the original domain‑driven design examples intact.

### What’s different in this fork

* **Consistent PostgreSQL environment** – Docker Compose provides the database for local demos and integration tests.
* **WildFly support** – in addition to GlassFish the app can now start on WildFly via the official Maven plugin.
* **More flexible testing** – fine‑grained Maven profiles based on
  the [Jakarta EE 10 template project](https://github.com/hantsy/jakartaee10-starter-boilerplate) make it easy to switch
  between Arquillian adapters.
* **Cleaner UI** – PrimeFaces is replaced with lightweight Bootstrap CSS and plain Facelets templates; all views were
  reorganised and tidied.
* **Expanded test coverage** – additional unit and integration tests exercise more use cases.
* **GitHub Actions automation** – builds, tests and code‑quality reports (Jacoco/SonarCloud) run on every push.

Eric’s book also featured a companion client application,
the [ddd sample regapp](https://github.com/citerus/dddsample-regapp), originally built with Spring and Swing. I’ve since
ported that sample to the Jakarta EE ecosystem using the following stacks:

* [cargotracker-regapp-javafx](https://github.com/hantsy/cargotracker-regapp) – CDI/Weld + JavaFX
* [cargotracker-regapp-quarkus-javafx](https://github.com/hantsy/quarkus-cargotracker-regapp) – Quarkus + Quarkus‑FX
  extension/JavaFX
* [cargotracker-regapp-kotlin-multiplatform](https://github.com/hantsy/cargotracker-regapp-kotlin-multiplatform) – Kotlin Multipleplatform(KMP) for Android, ios, Desktop(Swing) and Web.

---

## Screenshots

**Landing pages**

![Home](docs/images/home1.png)
![Home](docs/images/home2.png)

**Cargo tracking**
![Cargo tracking](docs/images/track.png)

**Dashboard**
![Dashboard](docs/images/dashboard.png)

## Getting started

### Requirements

* Java 21
* Apache Maven 3.9+
* Git
* Docker (for PostgreSQL)
* Application server:
  * [GlassFish v8](https://github.com/eclipse-ee4j/glassfish) **or**
  * [WildFly 40.0.0.Beta1+](https://www.wildfly.org/)

### Starting the database

> [!WARNING]
> Use a disposable database. On every application startup `SampleDataGenerator` deletes existing cargo,
> handling events, legs, voyages, carrier movements and locations before seeding the demo.
> Integration tests can also drop and recreate the schema. See [reliability recommendations](docs/robustness.md).

A `docker-compose.yml` file sits at the project root. To launch PostgreSQL:

```bash
cd /path/to/cargotracker
docker compose up postgres
```

The default configuration targets the same database for the application and integration tests.
Do not run the two against it at the same time.

### Running the application

#### GlassFish

```bash
mvn clean package cargo:run -Pglassfish
```

#### WildFly

```bash
mvn clean wildfly:run -Pwildfly
```

Once deployment finishes, open your browser at <http://localhost:8080/cargo-tracker>.

### Handling reports

`POST /rest/handling/reports` (relative to the application root) and the CSV importer use the same
completion time format, for example `2/22/2021 2:00 PM`. Supply a voyage for `LOAD` and `UNLOAD` only.
For `RECEIVE`, `CUSTOMS` and `CLAIM`, omit `voyageNumber` in JSON or leave the third CSV field empty:

```csv
2/22/2021 1:00 PM,ABC123,,USNYC,RECEIVE
2/22/2021 2:00 PM,ABC123,0200T,USNYC,LOAD
```

Malformed reports return HTTP 400 or are skipped and recorded in the batch failure directory.
HTTP 202 means queued for processing, not that the cargo, location and voyage were found.
The demo schedules upload scans every two minutes and skips a scan if a previous job is running.
Publish complete files into `/tmp/uploads` by rename. The job atomically moves them into
`/tmp/archive/inputs-<instance>-<timestamp>` before reading, so the upload and archive directories
must be on the same filesystem. Restart a failed batch execution to resume from its checkpoint;
do not re-upload the file. Original inputs are retained; purge completed archives according to
your retention policy.

## Testing

Tests are written with [JUnit](https://junit.org) and executed by [Arquillian](http://arquillian.org/). Multiple Maven
profiles allow you to choose the target container.

The default Maven build skips tests. To run the unit suite without Docker or an application server:

```bash
./mvnw clean test -Punit-test
```

> [!Note]
> Make sure the PostgreSQL container is running before launching any integration tests (see “Starting the database”
> above).

### Execute tests against GlassFish

```bash
mvn clean verify -Parq-glassfish-managed
```

### Execute tests against WildFly

```bash
mvn clean verify -Parq-wildfly-managed
```

> [!NOTE]
> For detailed configuration examples refer to
> the [Jakarta EE 9 template project](https://github.com/hantsy/jakartaee9-starter-boilerplate) or
> the [Jakarta EE 10 template project](https://github.com/hantsy/jakartaee10-starter-boilerplate) and the
> accompanying [guide](https://hantsy.github.io/jakartaee9-starter-boilerplate/).
