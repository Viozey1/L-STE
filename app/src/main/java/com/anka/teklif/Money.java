package com.anka.teklif;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;

public final class Money {
    private Money() {}
    public static final long MAX_PRICE = 100_000_000_00L;
    public static final int MAX_QTY = 10000;
    public static final Locale TR = Locale.forLanguageTag("tr-TR");
    public static long parse(String text) {
        String value = text.trim().replace("₺","").replace(" ","");
        if (value.contains(",")) value = value.replace(".", "").replace(",", ".");
        if (!value.matches("[0-9]+(\\.[0-9]{1,2})?")) throw new IllegalArgumentException("Geçerli bir tutar girin.");
        long cents = new BigDecimal(value).movePointRight(2).longValueExact();
        if (cents < 0 || cents > MAX_PRICE) throw new IllegalArgumentException("Tutar sınırı aşıldı.");
        return cents;
    }
    public static String format(long cents) {
        return NumberFormat.getCurrencyInstance(TR).format(BigDecimal.valueOf(cents,2));
    }
    public static String input(long cents) {
        return BigDecimal.valueOf(cents,2).toPlainString().replace('.', ',');
    }
    public static long net(long subtotal, long discount) { return Math.max(0, subtotal - Math.max(0, discount)); }
    public static long vat(long net, int percent) {
        if (percent < 0 || percent > 100) throw new IllegalArgumentException("KDV oranı geçersiz.");
        return BigDecimal.valueOf(net).multiply(BigDecimal.valueOf(percent)).divide(BigDecimal.valueOf(100),0,RoundingMode.HALF_UP).longValueExact();
    }
    public static long total(long subtotal, long discount, int percent) {
        long n = net(subtotal,discount); return Math.addExact(n,vat(n,percent));
    }
    public static String markup(long cost, long sale) {
        if (cost <= 0) return "—";
        return BigDecimal.valueOf(sale-cost).multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(cost),1,RoundingMode.HALF_UP).toPlainString().replace('.',',')+"%";
    }
}
