package org.example.Cache;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.Entities.Account;
import org.example.Entities.Admin;
import org.example.Entities.User;

import java.io.IOException;

public class AccountTypeAdapter extends JsonDeserializer<Account> {
    @Override
    public Account deserialize(JsonParser p, DeserializationContext ctxt) throws IOException, JsonProcessingException {
        ObjectMapper mapper = (ObjectMapper) p.getCodec();
        JsonNode node = mapper.readTree(p);

        String accountType = node.has("accountType") ? node.get("accountType").asText() : "USER";

        if ("ADMIN".equals(accountType)) {
            return mapper.treeToValue(node, Admin.class);
        } else {
            return mapper.treeToValue(node, User.class);
        }
    }
}
