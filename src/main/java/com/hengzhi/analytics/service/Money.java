package com.hengzhi.analytics.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {

    public static final int SCALE = 2;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    private Money() {
    }

    public static BigDecimal of(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(SCALE, ROUNDING);
        }
        return value.setScale(SCALE, ROUNDING);
    }

    public static BigDecimal amount(BigDecimal quantity, BigDecimal unitPrice) {
        return quantity.multiply(unitPrice).setScale(SCALE, ROUNDING);
    }

    public static BigDecimal divide(BigDecimal numerator, BigDecimal denominator) {
        if (numerator == null) {
            numerator = BigDecimal.ZERO;
        }
        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO.setScale(SCALE, ROUNDING);
        }
        return numerator.divide(denominator, SCALE, ROUNDING);
    }

    public static BigDecimal divide(BigDecimal numerator, long denominator) {
        return divide(numerator, BigDecimal.valueOf(denominator));
    }

    public static BigDecimal ratio(BigDecimal part, BigDecimal total) {
        if (part == null) {
            part = BigDecimal.ZERO;
        }
        if (total == null || total.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO.setScale(4, ROUNDING);
        }
        return part.divide(total, 4, ROUNDING);
    }
}
