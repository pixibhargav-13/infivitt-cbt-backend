package com.infivitt.cbt.questionbank.db;

import com.infivitt.cbt.common.json.Json;
import com.infivitt.cbt.questionbank.domain.OptionItem;
import com.infivitt.cbt.questionbank.domain.PairItem;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.core.type.TypeReference;

/** JSON text converters for the question's type-specific parts. */
public final class JsonConverters {

  private JsonConverters() {}

  @Converter
  public static class OptionList implements AttributeConverter<List<OptionItem>, String> {
    private static final TypeReference<List<OptionItem>> TYPE = new TypeReference<>() {};

    @Override
    public String convertToDatabaseColumn(List<OptionItem> v) {
      return Json.write(v == null ? List.of() : v);
    }

    @Override
    public List<OptionItem> convertToEntityAttribute(String s) {
      List<OptionItem> v = Json.read(s, TYPE);
      return v == null ? new ArrayList<>() : new ArrayList<>(v);
    }
  }

  @Converter
  public static class PairList implements AttributeConverter<List<PairItem>, String> {
    private static final TypeReference<List<PairItem>> TYPE = new TypeReference<>() {};

    @Override
    public String convertToDatabaseColumn(List<PairItem> v) {
      return Json.write(v == null ? List.of() : v);
    }

    @Override
    public List<PairItem> convertToEntityAttribute(String s) {
      List<PairItem> v = Json.read(s, TYPE);
      return v == null ? new ArrayList<>() : new ArrayList<>(v);
    }
  }
}
