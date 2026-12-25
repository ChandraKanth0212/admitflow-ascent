package com.admitflow.application;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class IndianPhoneNumberNormalizer {

    public String normalize(String phone) {
        if (phone == null || phone.isBlank()) {
            throw invalidPhone();
        }

        String normalized = phone.trim().replaceAll("[\\s-]", "");

        if (normalized.startsWith("+91")) {
            normalized = normalized.substring(3);
        } else if (normalized.startsWith("0091")) {
            normalized = normalized.substring(4);
        } else if (normalized.length() == 12
                && normalized.startsWith("91")) {
            normalized = normalized.substring(2);
        }

        if (!normalized.matches("[0-9]{10}")) {
            throw invalidPhone();
        }

        return normalized;
    }

    private ResponseStatusException invalidPhone() {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Student phone must be a valid 10-digit Indian mobile number"
        );
    }
}