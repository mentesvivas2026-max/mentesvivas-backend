package com.mentesvivas.backend.service.prescription;

import com.mentesvivas.backend.exception.common.ServiceUnavailableException;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SncrRangeExpander {

    public static final int MAX_RANGE = 1000;
    private static final Pattern NUMBER = Pattern.compile("^(.*?)(\\d+)$");

    private SncrRangeExpander() {
    }

    public static List<String> expand(NumberRange range) {
        if (range == null || range.start() == null || range.end() == null) {
            throw invalid();
        }
        Matcher start = NUMBER.matcher(range.start().trim());
        Matcher end = NUMBER.matcher(range.end().trim());
        if (!start.matches() || !end.matches() || !start.group(1).equals(end.group(1))
                || start.group(2).length() != end.group(2).length()) {
            throw invalid();
        }
        long first = Long.parseLong(start.group(2));
        long last = Long.parseLong(end.group(2));
        if (last < first || last - first + 1 > MAX_RANGE) {
            throw invalid();
        }
        int width = start.group(2).length();
        List<String> numbers = new ArrayList<>((int) (last - first + 1));
        for (long current = first; current <= last; current++) {
            numbers.add(start.group(1) + String.format("%0" + width + "d", current));
        }
        return numbers;
    }

    private static ServiceUnavailableException invalid() {
        return new ServiceUnavailableException("O SNCR devolveu uma faixa de numeracao invalida. Tente novamente.",
                null);
    }
}
