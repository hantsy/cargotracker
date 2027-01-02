package org.eclipse.cargotracker.infrastructure.persistence;

import jakarta.annotation.Priority;
import jakarta.annotation.Resource;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.Startup;
import jakarta.interceptor.Interceptor;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import jakarta.persistence.PersistenceUnit;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Creates the schema after the application datasource is available.
 * OpenLiberty cannot run persistence-unit schema generation while the
 * {@code @DataSourceDefinition} datasource is still a generic connection.
 */
@ApplicationScoped
public class SchemaSetup {
    private static final Logger LOGGER = Logger.getLogger(SchemaSetup.class.getName());
    private static final String SCHEMA_ACTION = "jakarta.persistence.schema-generation.database.action";

    @PersistenceUnit(unitName = "CargoTrackerUnit")
    private EntityManagerFactory entityManagerFactory;

    @Resource(lookup = "java:app/jdbc/CargoTrackerDatabase")
    private DataSource dataSource;

    // Run before sample-data observers. Those observers are transactional, and a
    // failed drop inside that transaction prevents the later create statements.
    public void init(@Observes @Priority(Interceptor.Priority.PLATFORM_BEFORE) Startup startup) {
        Object configuredAction = entityManagerFactory.getProperties().get(SCHEMA_ACTION);
        String action = configuredAction == null ? "none" : configuredAction.toString();
        if ("none".equals(action)) {
            return;
        }

        boolean dropAndCreate = "drop-and-create".equals(action);
        if (!dropAndCreate && tableExists("cargos")) {
            return;
        }

        LOGGER.log(Level.INFO, "Generating database schema with action {0}.", action);
        Map<String, Object> properties = new HashMap<>();
        properties.put(SCHEMA_ACTION, action);
        Persistence.generateSchema("CargoTrackerUnit", properties);
    }

    private boolean tableExists(String table) {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            return hasTable(metaData, table) || hasTable(metaData, table.toLowerCase());
        } catch (SQLException e) {
            throw new IllegalStateException("Could not inspect the database schema.", e);
        }
    }

    private boolean hasTable(DatabaseMetaData metaData, String table) throws SQLException {
        try (ResultSet tables = metaData.getTables(null, null, table, new String[] {"TABLE"})) {
            return tables.next();
        }
    }
}
