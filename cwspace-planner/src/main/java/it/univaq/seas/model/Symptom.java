package it.univaq.seas.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/** A symptom published by the Analyzer. {@code rooms} is null for the energy symptom. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Symptom(String symptomId, int alert, List<String> rooms) {
}
