package com.timecontour.enums;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum KeycloakEventType {

    REGISTER,
    UPDATE_EMAIL,
    UPDATE_PROFILE,
    UPDATE_PASSWORD,
    DELETE_ACCOUNT,
    LOGIN,
    LOGIN_ERROR,
    LOGOUT,
    CODE_TO_TOKEN,
    REFRESH_TOKEN,
    UNKNOWN;

    @JsonCreator
    public static KeycloakEventType fromValue(String value) {
        try {
            return valueOf(value);
        } catch (IllegalArgumentException | NullPointerException e) {
            return UNKNOWN;
        }
    }
}