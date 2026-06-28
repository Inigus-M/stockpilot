package com.stockpilot.util;

import com.stockpilot.exception.InvalidInputException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class ValidationUtilTest {

    @Test
    public void testValidSku() {
        assertTrue(ValidationUtil.isValidSku("ELE-1024"));
        assertTrue(ValidationUtil.isValidSku("GRO-0001"));
        assertFalse(ValidationUtil.isValidSku("ele-1024")); // lower case not allowed
        assertFalse(ValidationUtil.isValidSku("ELE1024"));   // hyphen required
        assertFalse(ValidationUtil.isValidSku("ELE-102"));    // 4 digits required
        assertFalse(ValidationUtil.isValidSku("ELES-1024"));  // 3 letters required
    }

    @Test
    public void testValidEmail() {
        assertTrue(ValidationUtil.isValidEmail("john.doe@example.com"));
        assertTrue(ValidationUtil.isValidEmail("support@company.co.uk"));
        assertFalse(ValidationUtil.isValidEmail("john.doeexample.com")); // missing @
        assertFalse(ValidationUtil.isValidEmail("john.doe@example"));     // missing TLD extension
    }

    @Test
    public void testValidPhone() {
        assertTrue(ValidationUtil.isValidPhone("0912345678"));
        assertTrue(ValidationUtil.isValidPhone("+84912345678"));
        assertFalse(ValidationUtil.isValidPhone("123456"));    // too short (min 9)
        assertFalse(ValidationUtil.isValidPhone("1234567890123456")); // too long (max 15)
        assertFalse(ValidationUtil.isValidPhone("0912-3456")); // letters or hyphens not allowed
    }

    @Test
    public void testValidateMethodsThrowException() {
        assertThrows(InvalidInputException.class, () -> ValidationUtil.validateSku("invalid"));
        assertThrows(InvalidInputException.class, () -> ValidationUtil.validateEmail("invalid"));
        assertThrows(InvalidInputException.class, () -> ValidationUtil.validatePhone("invalid"));
    }
}
