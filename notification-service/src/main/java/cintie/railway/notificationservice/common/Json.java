package cintie.railway.notificationservice.common;

import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class Json {

    private final ObjectMapper mapper;

    public Json(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public String write(Object value) {
        return mapper.writeValueAsString(value);
    }

    public <T> T read(String text, Class<T> type) {
        try {
            return mapper.readValue(text, type);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Некорректный JSON события: " + e.getMessage(), e);
        }
    }
}
