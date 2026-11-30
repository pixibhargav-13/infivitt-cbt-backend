package com.infivitt.cbt.common.json;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * One shared, thread-safe mapper for values persisted as JSON text (option lists, answer payloads,
 * tags). Kept apart from the HTTP mapper on purpose: what is on disk must not change shape when the
 * web layer's Jackson settings do.
 */
public final class Json {

  private static final JsonMapper MAPPER =
      JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();

  private Json() {}

  public static String write(Object value) {
    return value == null ? null : MAPPER.writeValueAsString(value);
  }

  public static <T> T read(String json, Class<T> type) {
    return json == null || json.isBlank() ? null : MAPPER.readValue(json, type);
  }

  public static <T> T read(String json, TypeReference<T> type) {
    return json == null || json.isBlank() ? null : MAPPER.readValue(json, type);
  }
}
