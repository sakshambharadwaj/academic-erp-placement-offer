package com.example.backend.dto;

import java.math.BigDecimal;
import java.util.*;
import tools.jackson.core.*;
import tools.jackson.databind.*;
import tools.jackson.databind.exc.MismatchedInputException;

/** Strict parsing scoped to the new API; existing course/auth JSON behavior is unchanged. */
public class PlacementCreateRequestDeserializer extends ValueDeserializer<PlacementCreateRequest> {
  @Override
  public PlacementCreateRequest deserialize(JsonParser p, DeserializationContext ctx) {
    if (p.currentToken() != JsonToken.START_OBJECT) throw invalid(p);
    Long organisation = null;
    String profile = null, description = null;
    List<Long> domains = null, specialisations = null;
    BigDecimal grade = null;
    Integer intake = null;
    Set<String> seen = new HashSet<>();
    while (p.nextToken() != JsonToken.END_OBJECT) {
      if (p.currentToken() != JsonToken.PROPERTY_NAME) throw invalid(p);
      String field = p.currentName();
      if (!seen.add(field)) throw invalid(p);
      p.nextToken();
      switch (field) {
        case "organisationId" -> organisation = id(p);
        case "profile" -> profile = string(p);
        case "description" -> description = string(p);
        case "domainIds" -> domains = ids(p);
        case "specialisationIds" -> specialisations = ids(p);
        case "minimumGrade" -> {
          if (p.currentToken() != JsonToken.VALUE_NULL) {
            if (p.currentToken() != JsonToken.VALUE_NUMBER_INT
                && p.currentToken() != JsonToken.VALUE_NUMBER_FLOAT) throw invalid(p);
            if (!p.getText().matches("-?(0|[1-9][0-9]*)(\\.[0-9]+)?")) throw invalid(p);
            grade = p.getDecimalValue();
          }
        }
        case "maximumIntake" -> {
          if (p.currentToken() != JsonToken.VALUE_NULL) {
            if (p.currentToken() != JsonToken.VALUE_NUMBER_INT) throw invalid(p);
            intake = p.getIntValue();
          }
        }
        default -> throw invalid(p); // Never accept caller-supplied identity/permission fields.
      }
    }
    return new PlacementCreateRequest(
        organisation, profile, description, domains, specialisations, grade, intake);
  }

  private Long id(JsonParser p) {
    if (p.currentToken() == JsonToken.VALUE_NULL) return null;
    if (p.currentToken() != JsonToken.VALUE_NUMBER_INT) throw invalid(p);
    return p.getLongValue();
  }

  private String string(JsonParser p) {
    if (p.currentToken() == JsonToken.VALUE_NULL) return null;
    if (p.currentToken() != JsonToken.VALUE_STRING) throw invalid(p);
    return p.getText();
  }

  private List<Long> ids(JsonParser p) {
    if (p.currentToken() == JsonToken.VALUE_NULL) return null;
    if (p.currentToken() != JsonToken.START_ARRAY) throw invalid(p);
    var ids = new ArrayList<Long>();
    while (p.nextToken() != JsonToken.END_ARRAY) {
      if (p.currentToken() == null) throw invalid(p);
      ids.add(id(p));
    }
    return ids;
  }

  private MismatchedInputException invalid(JsonParser p) {
    return MismatchedInputException.from(
        p, PlacementCreateRequest.class, "Invalid placement JSON shape or numeric format.");
  }
}
