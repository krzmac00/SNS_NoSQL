package org.example.Config;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.CqlSessionBuilder;
import com.datastax.oss.driver.api.core.config.DefaultDriverOption;
import com.datastax.oss.driver.api.core.config.DriverConfigLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.Properties;

public class CassandraConnectionManager implements AutoCloseable {
    private static final Logger logger = LoggerFactory.getLogger(CassandraConnectionManager.class);
    private static CassandraConnectionManager instance;
    private final CqlSession session;
    private final String keyspace;

    private CassandraConnectionManager(String propertiesFile) {
        Properties props = loadProperties(propertiesFile);

        String host = props.getProperty("cassandra.host", "localhost");
        int port = Integer.parseInt(props.getProperty("cassandra.port", "9042"));
        this.keyspace = props.getProperty("cassandra.keyspace", "sns");
        String datacenter = props.getProperty("cassandra.datacenter", "dc1");

        DriverConfigLoader configLoader = DriverConfigLoader.programmaticBuilder()
                .withDuration(DefaultDriverOption.REQUEST_TIMEOUT, Duration.ofSeconds(10))
                .withString(DefaultDriverOption.REQUEST_CONSISTENCY, "LOCAL_QUORUM")
                .withString(DefaultDriverOption.REQUEST_SERIAL_CONSISTENCY, "LOCAL_SERIAL")
                .build();

        CqlSessionBuilder builder = CqlSession.builder()
                .addContactPoint(new InetSocketAddress(host, port))
                .withLocalDatacenter(datacenter)
                .withConfigLoader(configLoader);

        // First connect without keyspace to create it if needed
        try (CqlSession tempSession = builder.build()) {
            createKeyspaceIfNotExists(tempSession);
        }

        // Now connect with keyspace
        this.session = builder.withKeyspace(keyspace).build();
        logger.info("Connected to Cassandra cluster, keyspace: {}", keyspace);
    }

    private void createKeyspaceIfNotExists(CqlSession session) {
        session.execute(
                "CREATE KEYSPACE IF NOT EXISTS " + keyspace +
                        " WITH replication = {'class': 'NetworkTopologyStrategy', 'dc1': 3}"
        );
        logger.info("Ensured keyspace {} exists", keyspace);
    }

    private Properties loadProperties(String propertiesFile) {
        Properties props = new Properties();
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(propertiesFile)) {
            if (is != null) {
                props.load(is);
            } else {
                logger.warn("Properties file {} not found, using defaults", propertiesFile);
            }
        } catch (IOException e) {
            logger.error("Error loading properties file: {}", e.getMessage());
        }
        return props;
    }

    public static synchronized CassandraConnectionManager getInstance() {
        if (instance == null) {
            instance = new CassandraConnectionManager("cassandra.properties");
        }
        return instance;
    }

    public static synchronized CassandraConnectionManager getInstance(String propertiesFile) {
        if (instance == null) {
            instance = new CassandraConnectionManager(propertiesFile);
        }
        return instance;
    }

    public CqlSession getSession() {
        return session;
    }

    public String getKeyspace() {
        return keyspace;
    }

    @Override
    public void close() {
        if (session != null && !session.isClosed()) {
            session.close();
            logger.info("Cassandra session closed");
        }
        instance = null;
    }
}
