package dev.featherparkour.presentation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

final class TimeFormatterTest {
    @Test
    void formatsConfiguredTokens() {
        final TimeFormatter formatter = new TimeFormatter();

        assertEquals(
                "01:18.472",
                formatter.format(78_472L, "<minutes>:<seconds>.<milliseconds>"));
        assertEquals(
                "1h 61m 01s 005ms",
                formatter.format(
                        3_661_005L,
                        "<hours>h <minutes>m <seconds>s <milliseconds>ms"));
    }
}
