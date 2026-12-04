package com.quickkart.resources;


public final class HttpStatus {

    private HttpStatus() {
    }

    // Success
    public static final org.springframework.http.HttpStatus OK = org.springframework.http.HttpStatus.OK; // 200
    public static final org.springframework.http.HttpStatus CREATED = org.springframework.http.HttpStatus.CREATED; // 201
    public static final org.springframework.http.HttpStatus NO_CONTENT = org.springframework.http.HttpStatus.NO_CONTENT; // 204

    // Client Error
    public static final org.springframework.http.HttpStatus BAD_REQUEST = org.springframework.http.HttpStatus.BAD_REQUEST; // 400
    public static final org.springframework.http.HttpStatus UNAUTHORIZED = org.springframework.http.HttpStatus.UNAUTHORIZED; // 401
    public static final org.springframework.http.HttpStatus FORBIDDEN = org.springframework.http.HttpStatus.FORBIDDEN; // 403
    public static final org.springframework.http.HttpStatus NOT_FOUND = org.springframework.http.HttpStatus.NOT_FOUND; // 404
    public static final org.springframework.http.HttpStatus CONFLICT = org.springframework.http.HttpStatus.CONFLICT; // 409
    public static final org.springframework.http.HttpStatus UNPROCESSABLE_ENTITY = org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY; // 422

    // Server Error
    public static final org.springframework.http.HttpStatus INTERNAL_SERVER_ERROR = org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR; // 500
    public static final org.springframework.http.HttpStatus BAD_GATEWAY = org.springframework.http.HttpStatus.BAD_GATEWAY; // 502
    public static final org.springframework.http.HttpStatus SERVICE_UNAVAILABLE = org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE; // 503
}

