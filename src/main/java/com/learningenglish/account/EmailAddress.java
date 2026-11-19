package com.learningenglish.account;

import java.util.Locale;

final class EmailAddress {

    private EmailAddress() {
    }

    static String normalize(String value) {
        return value == null ? null : value.strip().toLowerCase(Locale.ROOT);
    }
}
