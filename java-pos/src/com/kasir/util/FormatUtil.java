package com.kasir.util;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class FormatUtil {
    public static final String STORE_NAME = "Kedai Kopi Nusantara";
    public static final ZoneId WIB_ZONE = ZoneId.of("Asia/Jakarta");

    private static final Locale ID_LOCALE = new Locale("id", "ID");
    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("HH.mm").withZone(WIB_ZONE);
    private static final DateTimeFormatter CLOCK_FMT =
            DateTimeFormatter.ofPattern("HH.mm.ss").withZone(WIB_ZONE);
    private static final DateTimeFormatter DATE_TIME_FMT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, HH.mm", ID_LOCALE).withZone(WIB_ZONE);

    private FormatUtil() {
    }

    public static String formatRupiah(int amount) {
        NumberFormat nf = NumberFormat.getIntegerInstance(ID_LOCALE);
        return "Rp " + nf.format(amount);
    }

    public static LocalDate todayWib() {
        return LocalDate.now(WIB_ZONE);
    }

    public static Instant[] wibDayRange(LocalDate date) {
        Instant start = date.atStartOfDay(WIB_ZONE).toInstant();
        Instant end = date.plusDays(1).atStartOfDay(WIB_ZONE).toInstant().minusMillis(1);
        return new Instant[]{start, end};
    }

    public static Instant[] wibPeriodRange(String period, LocalDate today) {
        Instant end = today.plusDays(1).atStartOfDay(WIB_ZONE).toInstant().minusMillis(1);
        if ("7d".equalsIgnoreCase(period)) {
            Instant start = today.minusDays(6).atStartOfDay(WIB_ZONE).toInstant();
            return new Instant[]{start, end};
        }
        if ("month".equalsIgnoreCase(period)) {
            Instant start = today.withDayOfMonth(1).atStartOfDay(WIB_ZONE).toInstant();
            return new Instant[]{start, end};
        }
        return wibDayRange(today);
    }

    public static String formatWibTime(Instant instant) {
        return TIME_FMT.format(instant) + " WIB";
    }

    public static String formatWibClock(Instant instant) {
        return CLOCK_FMT.format(instant) + " WIB";
    }

    public static String formatWibDateTime(Instant instant) {
        return DATE_TIME_FMT.format(instant) + " WIB";
    }
}
