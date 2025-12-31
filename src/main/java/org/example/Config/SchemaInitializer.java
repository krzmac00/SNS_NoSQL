package org.example.Config;

import com.datastax.oss.driver.api.core.CqlSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.stream.Collectors;

public class SchemaInitializer {
    private static final Logger logger = LoggerFactory.getLogger(SchemaInitializer.class);

    public static void initializeSchema(CqlSession session) {
        try (InputStream is = SchemaInitializer.class.getClassLoader().getResourceAsStream("schema.cql")) {
            if (is == null) {
                logger.error("schema.cql not found in resources");
                return;
            }

            String schema = new BufferedReader(new InputStreamReader(is))
                    .lines()
                    .collect(Collectors.joining("\n"));

            // Split by semicolon and execute each statement
            String[] statements = schema.split(";");
            for (String statement : statements) {
                String trimmed = statement.trim();
                if (!trimmed.isEmpty() && !trimmed.startsWith("--")) {
                    try {
                        session.execute(trimmed);
                        String preview = trimmed.length() > 50
                                ? trimmed.substring(0, 50) + "..."
                                : trimmed;
                        logger.debug("Executed: {}", preview);
                    } catch (Exception e) {
                        logger.warn("Statement failed (may already exist): {}", e.getMessage());
                    }
                }
            }
            logger.info("Schema initialization completed");
        } catch (IOException e) {
            logger.error("Error reading schema file: {}", e.getMessage());
        }
    }
}
