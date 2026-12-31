package dev.minifactory.expensetrackers.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class MoneyTest {
    @Test
    public void groupedAmounts() {
        assertEquals(149900L, Money.parseMinor("1,499.00"));
        assertEquals(12345678L, Money.parseMinor("1,23,456.78"));
        assertEquals(12345600L, Money.parseMinor("123,456"));
        assertEquals(123456700L, Money.parseMinor("1,234,567"));
        assertEquals(125000L, Money.parseMinor("1250"));
    }

    @Test
    public void bareDecimalPoint() {
        assertEquals(50L, Money.parseMinor(".5"));
        assertEquals(500L, Money.parseMinor("5."));
    }

    @Test
    public void misplacedCommas() {
        for (String text : new String[] {
                "12,50", "1,2", "1,23", "1234,567", ",500", "500,", "1,,000", "1,000.5,0"}) {
            assertThrows(text, IllegalArgumentException.class, () -> Money.parseMinor(text));
        }
    }
}
