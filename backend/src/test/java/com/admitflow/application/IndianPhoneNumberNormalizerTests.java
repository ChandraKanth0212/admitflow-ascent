package com.admitflow.application;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class IndianPhoneNumberNormalizerTests {

    private final IndianPhoneNumberNormalizer normalizer =
            new IndianPhoneNumberNormalizer();

    @Test
    void acceptsPlainTenDigitNumber() {
        assertEquals("9876543210",
                normalizer.normalize("9876543210"));
    }

    @Test
    void removesSpacesAndDashes() {
        assertEquals("9876543210",
                normalizer.normalize(" 987 654-3210 "));
    }

    @Test
    void removesPlus91CountryCode() {
        assertEquals("9876543210",
                normalizer.normalize("+91 98765-43210"));
    }

    @Test
    void removes91CountryCodeWithoutPlus() {
        assertEquals("9876543210",
                normalizer.normalize("91 9876543210"));
    }

    @Test
    void removes0091InternationalPrefix() {
        assertEquals("9876543210",
                normalizer.normalize("0091-98765-43210"));
    }

    @Test
    void rejectsNullPhone() {
        assertBadRequest(null);
    }

    @Test
    void rejectsBlankPhone() {
        assertBadRequest("   ");
    }

    @Test
    void rejectsNumberWithFewerThanTenDigits() {
        assertBadRequest("987654321");
    }

    @Test
    void rejectsNumberWithTooManyDigits() {
        assertBadRequest("98765432101");
    }

    @Test
    void rejectsLettersAndUnsupportedCharacters() {
        assertBadRequest("98765ABCDE");
    }

    @Test
    void rejectsUnsupportedCountryCode() {
        assertBadRequest("+1 9876543210");
    }

    private void assertBadRequest(String phone) {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> normalizer.normalize(phone)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }
}