package com.albadiego.breakmarket.utils.patch;

import com.albadiego.breakmarket.exceptions.InvalidEnumStateException;
import com.albadiego.breakmarket.exceptions.UnsupportedPatchPathException;
import com.albadiego.breakmarket.utils.enums.BetState;
import com.albadiego.breakmarket.utils.enums.CoupleState;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class JsonPatchValidation {

    public static List<String> validateOperations(List<String> validOperations, List<Map<String, Object>> changes) {
        List<String> invalidOperations = new ArrayList<>();

        for(Map<String, Object> change: changes){
            Object rawOperation = change.get("op");
            String operation = rawOperation == null ? "" : rawOperation.toString();

            if(!validOperations.contains(operation)){
                invalidOperations.add(operation);
            }
        }

        return invalidOperations;
    }

    public static List<String> validatePaths(List<String> validPaths, List<Map<String, Object>> changes) {
        List<String> invalidPaths = new ArrayList<>();

        for(Map<String, Object> change: changes){
            Object rawPath = change.get("path");
            String path = rawPath == null ? "" : rawPath.toString();

            if(!validPaths.contains(path)){
                invalidPaths.add(path);
            }
        }

        return invalidPaths;
    }

    public static <T extends Enum<T>> List<List<String>> validateState(List<Map<String, Object>> changes, Class<T> type, String field) {
        List<List<String>> invalidStates = new ArrayList<>();

        for(Map<String, Object> change: changes){
            Object rawValue = change.get("value");
            Object rawPath = change.get("path");
            String value = rawValue == null ? "" : rawValue.toString();
            String path = rawPath == null ? "" : rawPath.toString();

            // Comprobar si el campo es del estado a validar
            if(path.equals(field)){
                // Comprobar si el estado es válido
                try {
                    Enum.valueOf(type, value.toUpperCase(java.util.Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    // Si no es válido, añadirlo a la lista
                    invalidStates.add(List.of(path, value));
                }
            }
        }

        return invalidStates;
    }

    public static <T extends Enum<T>> List<List<String>> validateDates(List<Map<String, Object>> changes, List<String> fields) {
        List<List<String>> invalidDates = new ArrayList<>();

        for(Map<String, Object> change: changes){
            Object rawValue = change.get("value");
            Object rawPath = change.get("path");
            String value = rawValue == null ? "" : rawValue.toString();
            String path = rawPath == null ? "" : rawPath.toString();

            // Comprobar si el campo es de la fecha a validar
            if(fields.contains(path)){
                // Comprobar si el estado es válido
                try {
                    LocalDate localDate = LocalDate.parse(value);
                } catch (DateTimeParseException e) {
                    // Si no es válido, añadirlo a la lista
                    invalidDates.add(List.of(path, value));
                }
            }
        }

        return invalidDates;
    }
}
