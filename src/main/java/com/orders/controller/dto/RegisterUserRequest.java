package com.orders.controller.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * Body for registering a new user.
 */
@Getter
@Setter
public class RegisterUserRequest {

    /** Full name (required, at most 100 characters). */
    private String name;

    /** Email address (required, unique, stored lower-cased). */
    private String email;

    /** Optional phone number, digits with an optional leading '+', 7-15 digits; unique when present. */
    private String phone;

    public RegisterUserRequest() {
    }

    public RegisterUserRequest(String name, String email, String phone) {
        this.name = name;
        this.email = email;
        this.phone = phone;
    }
}
