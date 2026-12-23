package org.eclipse.cargotracker.infrastructure.persistence;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.Priority;
import jakarta.annotation.Resource;
import jakarta.annotation.sql.DataSourceDefinition;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.Startup;
import jakarta.interceptor.Interceptor;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import jakarta.persistence.PersistenceUnit;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

@DataSourceDefinition(
        name = "java:app/jdbc/CargoTrackerDatabase",
        className = "org.postgresql.xa.PGXADataSource",
        url = "jdbc:postgresql://localhost:5432/cargotracker",
        user = "user",
        password = "password")
@ApplicationScoped
public class DatabaseSetup {
    private static final Logger LOGGER = Logger.getLogger(DatabaseSetup.class.getName());
    private static final String SCHEMA_GENERATION_ACTION =
            "jakarta.persistence.schema-generation.database.action";

    @Resource(lookup = "java:app/jdbc/CargoTrackerDatabase")
    private DataSource dataSource;

    @PersistenceUnit(unitName = "CargoTrackerUnit")
    private EntityManagerFactory entityManagerFactory;

    @PostConstruct
    public void init() {
        LOGGER.config("calling DatabaseSetup...");
        LOGGER.log(Level.INFO, "dataSource is available: {0}", dataSource != null);

        try (Connection connection = dataSource.getConnection()) {
            LOGGER.log(
                    Level.INFO,
                    "connect to: {0}",
                    connection.getMetaData().getDatabaseProductName()
                            + "-"
                            + connection.getCatalog());
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "database connection failed: {0}", e);
        }
    }

    /**
     * OpenLiberty builds the persistence unit while the application is starting, before
     * {@code java:app} can be resolved, so the schema action in {@code persistence.xml} cannot
     * reach the database. Run that same action again after startup, before sample data is loaded.
     */
    public void generateSchema(
            @Observes @Priority(Interceptor.Priority.PLATFORM_BEFORE) Startup startup) {
        Object action = entityManagerFactory.getProperties().get(SCHEMA_GENERATION_ACTION);
        if (action == null || "none".equalsIgnoreCase(action.toString())) {
            return;
        }

        LOGGER.log(Level.INFO, "Generating schema with action {0}", action);
        Map<String, Object> properties = new HashMap<>();
        properties.put(SCHEMA_GENERATION_ACTION, action.toString());
        Persistence.generateSchema("CargoTrackerUnit", properties);
    }
}
