package btvn.it213_ss4_ex3.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;

public record IncidentExtraction(
        @JsonProperty(required = true) String orderCode,
        @JsonProperty(required = true) String licensePlate,
        @JsonProperty(required = true) String incidentType,
        @JsonProperty(required = true) String urgency
) {}