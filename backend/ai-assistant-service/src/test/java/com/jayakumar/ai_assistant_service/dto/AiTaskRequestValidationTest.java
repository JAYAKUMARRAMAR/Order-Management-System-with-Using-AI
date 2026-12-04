package com.jayakumar.ai_assistant_service.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class AiTaskRequestValidationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidatorFactory() {
        validatorFactory.close();
    }

    @Test
    void requiresRoleInstructionsInputAndOutputFormat() {
        AiTaskRequest request = new AiTaskRequest(null, " ", null, null, "");

        Set<String> invalidFields = validator.validate(request).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());

        assertEquals(Set.of("role", "instructions", "input", "outputFormat"), invalidFields);
    }

    @Test
    void acceptsMissingOptionalConstraints() {
        AiTaskRequest request = new AiTaskRequest(
                "assistant",
                "Summarize the input",
                null,
                "A short source",
                "text");

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void rejectsValuesThatExceedIndividualFieldLimits() {
        AiTaskRequest request = new AiTaskRequest(
                "r".repeat(101),
                "i".repeat(4001),
                "c".repeat(4001),
                "x".repeat(10001),
                "f".repeat(21));

        Set<String> invalidFields = validator.validate(request).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());

        assertEquals(
                Set.of("role", "instructions", "constraints", "input", "outputFormat"),
                invalidFields);
    }
}
