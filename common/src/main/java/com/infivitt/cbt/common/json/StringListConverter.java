package com.infivitt.cbt.common.json;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.core.type.TypeReference;

/** {@code List<String>} stored as a JSON array in a text column. Never yields null. */
@Converter
public class StringListConverter implements AttributeConverter<List<String>, String> {

  private static final TypeReference<List<String>> TYPE = new TypeReference<>() {};

  @Override
  public String convertToDatabaseColumn(List<String> attribute) {
    return Json.write(attribute == null ? List.of() : attribute);
  }

  @Override
  public List<String> convertToEntityAttribute(String dbData) {
    List<String> list = Json.read(dbData, TYPE);
    return list == null ? new ArrayList<>() : new ArrayList<>(list);
  }
}
