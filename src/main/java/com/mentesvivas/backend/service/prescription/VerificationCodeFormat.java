package com.mentesvivas.backend.service.prescription;

import java.util.Locale;
import java.util.regex.Pattern;

public final class VerificationCodeFormat {

    public static final String PREFIX = "MV-";
    private static final Pattern STORED = Pattern.compile("MV-[A-Z0-9]{8}");
    private static final int GROUP = 4;

    private VerificationCodeFormat() {
    }

    public static String display(String code) {
        if (code == null || !STORED.matcher(code).matches()) {
            return code;
        }
        int split = PREFIX.length() + GROUP;
        return code.substring(0, split) + "-" + code.substring(split);
    }

    public static String normalize(String input) {
        if (input == null) {
            return null;
        }
        String raw = input.strip();
        if (!raw.regionMatches(true, 0, PREFIX, 0, PREFIX.length())) {
            return raw;
        }
        String body = raw.substring(PREFIX.length()).replace("-", "").replace(" ", "");
        return PREFIX + body.toUpperCase(Locale.ROOT);
    }
}
