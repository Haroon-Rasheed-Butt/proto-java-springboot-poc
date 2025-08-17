package com.microservice.poc.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.util.*;

public class SchemaValidator {
    private static final ObjectMapper mapper = new ObjectMapper();
    private static final JsonSchemaFactory factory = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V4);

    private SchemaValidator() {
        // Private constructor to prevent instantiation
    }

    public static ValidationResult validateEntity(Class<?> entityClass) {
        try {
            String schemaPath = String.format("/json/%s.schema.json", entityClass.getSimpleName());
            Resource schemaResource = new PathMatchingResourcePatternResolver()
                    .getResource("classpath:" + schemaPath);

            if (!schemaResource.exists()) {
                return ValidationResult.failed(
                    String.format("Schema file not found for entity %s at %s", 
                    entityClass.getSimpleName(), schemaPath)
                );
            }

            JsonSchema schema = factory.getSchema(schemaResource.getInputStream());
            JsonNode entityNode = generateJsonNodeFromClass(entityClass);
            Set<ValidationMessage> validationMessages = schema.validate(entityNode);

            if (!validationMessages.isEmpty()) {
                List<String> errors = new ArrayList<>();
                for (ValidationMessage msg : validationMessages) {
                    errors.add(formatValidationError(msg, entityClass));
                }
                return ValidationResult.failed(errors);
            }

            // Additional custom validations for deeper comparison
            JsonNode schemaNode = mapper.readTree(schemaResource.getInputStream());
            List<String> customErrors = validateAdditionalConstraints(entityClass, schemaNode);
            
            if (!customErrors.isEmpty()) {
                return ValidationResult.failed(customErrors);
            }

            return ValidationResult.passed();

        } catch (Exception e) {
            return ValidationResult.failed(
                String.format("Error validating entity %s: %s", 
                entityClass.getSimpleName(), e.getMessage())
            );
        }
    }

    private static JsonNode generateJsonNodeFromClass(Class<?> clazz) {
        ObjectNode node = mapper.createObjectNode();
        for (Field field : clazz.getDeclaredFields()) {
            String fieldName = field.getName();
            Class<?> fieldType = field.getType();
            
            if (Collection.class.isAssignableFrom(fieldType)) {
                Class<?> genericType = (Class<?>) ((ParameterizedType) field.getGenericType())
                    .getActualTypeArguments()[0];
                node.put(fieldName, getJsonSchemaType(genericType));
            } else {
                node.put(fieldName, getJsonSchemaType(fieldType));
            }
        }
        return node;
    }

    private static String getJsonSchemaType(Class<?> type) {
        if (String.class.equals(type)) return "string";
        if (Integer.class.equals(type) || int.class.equals(type)) return "integer";
        if (Long.class.equals(type) || long.class.equals(type)) return "integer";
        if (Boolean.class.equals(type) || boolean.class.equals(type)) return "boolean";
        if (Double.class.equals(type) || double.class.equals(type)) return "number";
        if (Float.class.equals(type) || float.class.equals(type)) return "number";
        if (type.isEnum()) return "string";
        return "object";
    }

    private static List<String> validateAdditionalConstraints(Class<?> entityClass, JsonNode schemaNode) {
        List<String> errors = new ArrayList<>();
        JsonNode properties = schemaNode.get("properties");
        Set<String> schemaFields = new HashSet<>();
        if (properties != null) {
            properties.fieldNames().forEachRemaining(schemaFields::add);
        }

        // Check for missing fields in entity
        Set<String> entityFields = new HashSet<>();
        for (Field field : entityClass.getDeclaredFields()) {
            entityFields.add(field.getName());
        }

        for (String schemaField : schemaFields) {
            if (!entityFields.contains(schemaField)) {
                errors.add(String.format("Required field '%s' from schema is missing in entity %s", 
                    schemaField, entityClass.getSimpleName()));
            }
        }

        // Check for extra fields in entity
        for (String entityField : entityFields) {
            if (!schemaFields.contains(entityField)) {
                errors.add(String.format("Extra field '%s' in entity %s is not defined in schema", 
                    entityField, entityClass.getSimpleName()));
            }
        }

        return errors;
    }

    private static String formatValidationError(ValidationMessage msg, Class<?> entityClass) {
        return String.format("Validation error in %s: %s at path: %s", 
            entityClass.getSimpleName(), msg.getMessage(), msg.getPath());
    }

    public static class ValidationResult {
        private final boolean valid;
        private final List<String> errors;

        private ValidationResult(boolean valid, List<String> errors) {
            this.valid = valid;
            this.errors = errors;
        }

        public static ValidationResult passed() {
            return new ValidationResult(true, Collections.emptyList());
        }

        public static ValidationResult failed(String error) {
            return new ValidationResult(false, Collections.singletonList(error));
        }

        public static ValidationResult failed(List<String> errors) {
            return new ValidationResult(false, errors);
        }

        public boolean isValid() {
            return valid;
        }

        public List<String> getErrors() {
            return errors;
        }
    }
}