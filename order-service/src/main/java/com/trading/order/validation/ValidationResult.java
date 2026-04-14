package com.trading.order.validation;

/**
 * Immutable result of validation.
 *
 * @param passed true if validation passed
 * @param reason reason for failure (null if passed)
 */
public record ValidationResult(boolean passed, String reason) {

    /**
     * Create a successful validation result.
     *
     * @return ValidationResult with passed=true
     */
    public static ValidationResult success() {
        return new ValidationResult(true, null);
    }

    /**
     * Create a failed validation result with a reason.
     *
     * @param reason explanation for failure
     * @return ValidationResult with passed=false
     */
    public static ValidationResult failure(String reason) {
        return new ValidationResult(false, reason);
    }
}
