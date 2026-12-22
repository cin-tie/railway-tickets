package cintie.railway.catalogservice.outbox;

import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** Единственное место, зависящее от версии Jackson. */
@Component
public class Json {

    private final ObjectMapper mapper;

    public Json(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public String write(Object value) {
        return mapper.writeValueAsString(value);
    }
}
