package com.stockpilot.util;

import com.stockpilot.exception.InvalidInputException;
import java.util.regex.Pattern;

public class ValidationUtil {
    private static final Pattern SKU_PATTERN = Pattern.compile("^[A-Z]{3}-\\d{4}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,6}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+?[0-9]{9,15}$");

    public static boolean isValidSku(String sku) {
        return sku != null && SKU_PATTERN.matcher(sku).matches();
    }

    public static boolean isValidEmail(String email) {
        return email != null && EMAIL_PATTERN.matcher(email).matches();
    }

    public static boolean isValidPhone(String phone) {
        return phone != null && PHONE_PATTERN.matcher(phone).matches();
    }

    public static void validateSku(String sku) {
        if (!isValidSku(sku)) {
            throw new InvalidInputException("Invalid SKU: '" + sku + "'. SKU must match format AAA-1234 (3 uppercase letters, hyphen, 4 digits).");
        }
    }

    public static void validateEmail(String email) {
        if (!isValidEmail(email)) {
            throw new InvalidInputException("Invalid email format: '" + email + "'.");
        }
    }

    public static void validatePhone(String phone) {
        if (!isValidPhone(phone)) {
            throw new InvalidInputException("Invalid phone format: '" + phone + "'. Phone must be 9-15 digits and optionally start with '+'.");
        }
    }
}
