package org.example;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.config.DefaultDriverOption;
import com.datastax.oss.driver.api.core.config.DriverConfigLoader;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.Objects;
import java.util.stream.Collectors;

public abstract class BaseCassandraRepositoryTest {

    protected static final String KEYSPACE = "sns_test";
    protected static CqlSession session;

    @BeforeAll
    static void setUpCassandra() {
        DriverConfigLoader configLoader = DriverConfigLoader.programmaticBuilder()
                .withDuration(DefaultDriverOption.REQUEST_TIMEOUT, Duration.ofSeconds(30))
                .withDuration(DefaultDriverOption.CONNECTION_INIT_QUERY_TIMEOUT, Duration.ofSeconds(30))
                .withString(DefaultDriverOption.REQUEST_CONSISTENCY, "LOCAL_ONE")
                .build();

        // First connect without keyspace to create schema
        CqlSession initSession = CqlSession.builder()
                .addContactPoint(new InetSocketAddress("localhost", 9042))
                .withLocalDatacenter("dc1")
                .withConfigLoader(configLoader)
                .build();

        initializeSchema(initSession);
        initSession.close();

        // Now connect with keyspace for tests
        session = CqlSession.builder()
                .addContactPoint(new InetSocketAddress("localhost", 9042))
                .withLocalDatacenter("dc1")
                .withKeyspace(KEYSPACE)
                .withConfigLoader(configLoader)
                .build();
    }

    private static void initializeSchema(CqlSession initSession) {
        // Create keyspace
        initSession.execute(String.format(
                "CREATE KEYSPACE IF NOT EXISTS %s WITH replication = " +
                "{'class': 'SimpleStrategy', 'replication_factor': 1}", KEYSPACE));

        // Read and execute schema.cql
        try {
            var resourceStream = BaseCassandraRepositoryTest.class
                    .getClassLoader()
                    .getResourceAsStream("schema.cql");

            if (resourceStream == null) {
                throw new RuntimeException("schema.cql not found in classpath");
            }

            String schema = new BufferedReader(new InputStreamReader(resourceStream))
                    .lines()
                    .collect(Collectors.joining("\n"));

            // Split by semicolon and execute each statement
            for (String statement : schema.split(";")) {
                // Remove comment lines first, then trim
                String cleaned = statement.lines()
                        .filter(line -> !line.trim().startsWith("--"))
                        .collect(Collectors.joining("\n"))
                        .trim();

                if (!cleaned.isEmpty()) {
                    // Execute with explicit keyspace
                    String withKeyspace = cleaned.replace("CREATE TABLE IF NOT EXISTS ",
                            "CREATE TABLE IF NOT EXISTS " + KEYSPACE + ".");
                    initSession.execute(withKeyspace);
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to initialize schema", e);
        }
    }

    @AfterAll
    static void tearDown() {
        if (session != null) {
            session.close();
        }
    }

    protected void truncateAllTables() {
        String[] tables = {
                "accounts", "accounts_by_email", "boards", "board_members",
                "posts", "posts_by_board", "posts_by_creator", "comments",
                "post_reactions", "comment_reactions"
        };
        for (String table : tables) {
            session.execute("TRUNCATE " + KEYSPACE + "." + table);
        }
    }
}
