package com.riigiluup.statistics;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Splits a date range into consecutive, non-overlapping windows of at most one year.
 * Since 11.12.2026 the Riigikogu statistics and speech-count endpoints reject a range longer
 * than one year (HTTP 418 "Maximum time period is 1 year"), so term-wide figures are fetched
 * per window and summed. Windows are anchored at {@code from}, so for the term start every
 * window except the last one is a closed, unchanging past period.
 */
public final class YearWindows {

    public record Window(LocalDate from, LocalDate to) {
    }

    private YearWindows() {
    }

    public static List<Window> of(LocalDate from, LocalDate to) {
        List<Window> out = new ArrayList<>();
        if (from == null || to == null || to.isBefore(from)) return out;
        LocalDate start = from;
        while (!start.isAfter(to)) {
            LocalDate end = start.plusYears(1).minusDays(1);
            if (end.isAfter(to)) end = to;
            out.add(new Window(start, end));
            start = end.plusDays(1);
        }
        return out;
    }
}
