package com.quickkart.resources;

public final class Message {

    private Message() {

    }

    // ============ COMMON MESSAGES ============
    public static final String BAD_REQUEST = "Bad request. Please check your input.";
    public static final String UNAUTHORIZED = "Unauthorized. Please login first.";
    public static final String FORBIDDEN = "Forbidden. You do not have permission.";
    public static final String NOT_FOUND = "Resource not found.";
    public static final String CONFLICT = "Resource already exists.";
    public static final String INTERNAL_ERROR = "Internal server error. Please try again later.";

    // ============ PRODUCT MESSAGES ============
    public static final String PRODUCT_NOT_FOUND = "Product not found with id: ";
    public static final String PRODUCT_ALREADY_EXISTS = "Product already exists with name: ";
    public static final String PRODUCT_STOCK_LOW = "Product stock is low. Only ";
    public static final String PRODUCT_INVALID_PRICE = "Product price must be greater than 0. You provided: ";
    public static final String PRODUCT_INVALID_STOCK = "Product stock cannot be negative. You provided: ";
    public static final String PRODUCT_INVALID_CATEGORY = "Product category is invalid: ";

    // ============ USER MESSAGES ============
    public static final String USER_NOT_FOUND = "User not found with id: ";
    public static final String USER_ALREADY_EXISTS = "User already exists with email: ";
    public static final String USER_INVALID_EMAIL = "User email format is invalid: ";
    public static final String USER_INVALID_PASSWORD = "User password must be at least 8 characters long.";
    public static final String USER_INVALID_CREDENTIALS = "User email or password is invalid.";
    public static final String USER_ACCOUNT_DISABLED = "User account is disabled. Please contact support.";

    // ============ ORDER MESSAGES ============
    public static final String ORDER_NOT_FOUND = "Order not found with id: ";
    public static final String ORDER_ALREADY_CANCELLED = "Order is already cancelled with id: ";
    public static final String ORDER_PAYMENT_FAILED = "Order payment failed for order id: ";
}
