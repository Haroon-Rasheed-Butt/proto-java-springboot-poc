package com.microservice.poc.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.reflections.Reflections;
import org.reflections.scanners.SubTypesScanner;
import org.reflections.scanners.TypeAnnotationsScanner;
import org.reflections.util.ClasspathHelper;
import org.reflections.util.ConfigurationBuilder;
import com.microservice.poc.entities.User;

import jakarta.persistence.Entity;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

public class EntitySchemaValidationTest {

    private final Reflections reflections = new Reflections(new ConfigurationBuilder()
            .setUrls(ClasspathHelper.forPackage("com.microservice.poc.entities"))
            .setScanners(new SubTypesScanner(false), new TypeAnnotationsScanner()));

    @Test
    void validateUserEntitySchema() {
        SchemaValidator.ValidationResult result = SchemaValidator.validateEntity(User.class);
        if (!result.isValid()) {
            StringBuilder errorMessage = new StringBuilder()
                .append("\nSchema validation failed for User entity:\n");
            result.getErrors().forEach(error -> 
                errorMessage.append("- ").append(error).append("\n")
            );
            fail(errorMessage.toString());
        }
        assertTrue(result.isValid(), "User entity should match its schema");
    }

    @TestFactory
    Stream<DynamicTest> validateAllEntities() {
        Set<Class<?>> entityClasses = reflections.getTypesAnnotatedWith(Entity.class);
        
        return entityClasses.stream()
                .map(entityClass -> DynamicTest.dynamicTest(
                    "Validating " + entityClass.getSimpleName(),
                    () -> {
                        SchemaValidator.ValidationResult result = SchemaValidator.validateEntity(entityClass);
                        if (!result.isValid()) {
                            StringBuilder errorMessage = new StringBuilder()
                                .append("\nSchema validation failed for entity: ")
                                .append(entityClass.getSimpleName())
                                .append("\nErrors:\n");
                            
                            result.getErrors().forEach(error -> 
                                errorMessage.append("- ").append(error).append("\n")
                            );
                            
                            fail(errorMessage.toString());
                        }
                        
                        assertTrue(result.isValid(), 
                            "Schema validation failed for " + entityClass.getSimpleName());
                    }
                ));
    }
}