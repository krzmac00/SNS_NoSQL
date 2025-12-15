package org.example.Cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class RedisSerializer {
    private static final Logger logger = LoggerFactory.getLogger(RedisSerializer.class);
    private final ObjectMapper objectMapper;

    public RedisSerializer() {
        SimpleModule objectIdModule = new SimpleModule();
        objectIdModule.addSerializer(ObjectId.class, new ToStringSerializer());
        objectIdModule.addDeserializer(ObjectId.class, new ObjectIdDeserializer());

        this.objectMapper = JsonMapper.builder()
                .addModule(new JavaTimeModule())
                .addModule(objectIdModule)
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build();
    }

    public <T> String serialize(T object) {
        if (object == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(object);
        } catch (JsonProcessingException e) {
            logger.error("Error serializing object: {}", e.getMessage());
            throw new RuntimeException("Serialization error", e);
        }
    }

    public <T> T deserialize(String json, Class<T> clazz) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, clazz);
        } catch (JsonProcessingException e) {
            logger.error("Error deserializing to {}: {}", clazz.getSimpleName(), e.getMessage());
            throw new RuntimeException("Deserialization error", e);
        }
    }

    public <T> T deserialize(String json, TypeReference<T> typeRef) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, typeRef);
        } catch (JsonProcessingException e) {
            logger.error("Error deserializing with TypeReference: {}", e.getMessage());
            throw new RuntimeException("Deserialization error", e);
        }
    }

    public ObjectMapper getObjectMapper() {
        return objectMapper;
    }
}
