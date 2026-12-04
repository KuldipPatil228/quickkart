package com.quickkart.resources;


public final class HttpCode {

    private HttpCode() {
    }

    // Common Error Codes
    public static final String BAD_REQUEST = "BAD_REQUEST";
    public static final String UNAUTHORIZED = "UNAUTHORIZED";
    public static final String FORBIDDEN = "FORBIDDEN";
    public static final String NOT_FOUND = "NOT_FOUND";
    public static final String CONFLICT = "CONFLICT";
    public static final String VALIDATION_FAILED = "VALIDATION_FAILED";
    public static final String INTERNAL_ERROR = "INTERNAL_ERROR";
    public static final String SERVICE_UNAVAILABLE = "SERVICE_UNAVAILABLE";

    // Product Error Codes
    public static final String PRODUCT_NOT_FOUND = "PRODUCT_NOT_FOUND";
    public static final String PRODUCT_ALREADY_EXISTS = "PRODUCT_ALREADY_EXISTS";
    public static final String STOCK_LOW = "STOCK_LOW";
    public static final String INVALID_PRICE = "INVALID_PRICE";
    public static final String INVALID_STOCK = "INVALID_STOCK";
    public static final String INVALID_CATEGORY = "INVALID_CATEGORY";

    // User Error Codes
    public static final String USER_NOT_FOUND = "USER_NOT_FOUND";
    public static final String USER_ALREADY_EXISTS = "USER_ALREADY_EXISTS";
    public static final String INVALID_CREDENTIALS = "INVALID_CREDENTIALS";
    public static final String INVALID_EMAIL = "INVALID_EMAIL";
    public static final String INVALID_PASSWORD = "INVALID_PASSWORD";
    public static final String ACCOUNT_DISABLED = "ACCOUNT_DISABLED";

    // Order Error Codes (Baad me kaam aayega)
    public static final String ORDER_NOT_FOUND = "ORDER_NOT_FOUND";
    public static final String ORDER_ALREADY_CANCELLED = "ORDER_ALREADY_CANCELLED";
    public static final String PAYMENT_FAILED = "PAYMENT_FAILED";
}