package com.anka.teklif;
public final class MoneyTest {
    private static void eq(long actual,long expected){if(actual!=expected)throw new AssertionError(actual+" != "+expected);}
    public static void main(String[] args){
        eq(Money.parse("1.500,25"),150025);eq(Money.parse("1500.25"),150025);eq(Money.parse("0"),0);
        eq(Money.parse(Money.input(150025)),150025);
        eq(Money.total(1400000,100000,20),1560000);
        eq(Money.net(100,1000),0);eq(Money.vat(1,50),1);eq(Money.vat(101,18),18);
        try{Money.parse("-1");throw new AssertionError("negative accepted");}catch(IllegalArgumentException expected){}
        try{Money.parse("NaN");throw new AssertionError("NaN accepted");}catch(IllegalArgumentException expected){}
        try{Money.vat(100,101);throw new AssertionError("vat accepted");}catch(IllegalArgumentException expected){}
        System.out.println("Money tests passed");
    }
}
