package com.medihome.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class NumberToWordsUtil {

    private NumberToWordsUtil() {}

    public static String toTakaString(BigDecimal amount) {
        if (amount == null) {
            return "0.00 Taka Only";
        }
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString() + " Taka Only";
    }
}
