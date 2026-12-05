package com.careerflow.domain.valueobjects;

/** Brazilian company registry number (CNPJ) normalization and check-digit validation. */
public final class Cnpj {

    private static final int[] FIRST = {5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};
    private static final int[] SECOND = {6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};

    private Cnpj() {
    }

    /** Returns the 14 digits, or null for a blank value; throws IllegalArgumentException when invalid. */
    public static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String digits = value.replaceAll("[.\\-/\\s]", "");
        if (!digits.matches("\\d{14}") || digits.chars().distinct().count() == 1
                || checkDigit(digits, FIRST) != digits.charAt(12) - '0'
                || checkDigit(digits, SECOND) != digits.charAt(13) - '0') {
            throw new IllegalArgumentException("Invalid CNPJ");
        }
        return digits;
    }

    private static int checkDigit(String digits, int[] weights) {
        int sum = 0;
        for (int i = 0; i < weights.length; i++) {
            sum += (digits.charAt(i) - '0') * weights[i];
        }
        int rest = sum % 11;
        return rest < 2 ? 0 : 11 - rest;
    }
}
