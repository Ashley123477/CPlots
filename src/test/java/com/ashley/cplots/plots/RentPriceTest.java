package com.ashley.cplots.plots;

import com.ashley.cplots.api.util.helper.RentPrice;
import java.math.BigInteger;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RentPriceTest {
    @Test void fullPriceFreeAndPaidTimeBoundaries() {
        assertEquals(100, RentPrice.quote(100,3600,0));
        assertEquals(100, RentPrice.quote(100,3600,-1));
        assertEquals(0, RentPrice.quote(100,3600,3600));
        assertEquals(0, RentPrice.quote(100,3600,Integer.MAX_VALUE));
        assertEquals(0, RentPrice.quote(0,3600,0));
        assertEquals(0, RentPrice.quote(-1,3600,0));
        assertThrows(IllegalArgumentException.class, () -> RentPrice.quote(100,0,0));
    }
    @Test void reproductionsRetainExactLargeAndNearIntegerPrices() {
        assertEquals(9_007_199_254_740_993L, RentPrice.quote(9_007_199_254_740_993L,3600,0));
        assertEquals(1_799_999_999L, RentPrice.quote(1_799_999_999L,1_800_000_000,1));
        assertEquals(1, RentPrice.quote(1,3600,3599));
        assertEquals(34, RentPrice.quote(100,3,2));
    }
    @Test void maximumLongPricesNeverOverflowAndStayWithinCap() {
        for(int duration : new int[]{1,2,3600,Integer.MAX_VALUE})
            for(int remaining : new int[]{0,1,duration/2,duration-1,duration,Integer.MAX_VALUE})
                exact(Long.MAX_VALUE,duration,remaining);
    }
    @Test void generatedQuotesMatchIndependentBigIntegerOracle() {
        var random = new Random(143015);
        for(int i=0;i<10_000;i++) exact(random.nextLong() & Long.MAX_VALUE,
                random.nextInt(Integer.MAX_VALUE)+1,random.nextInt());
    }
    private static void exact(long cost,int duration,int remaining) {
        long missing = duration - Math.min(duration, Math.max(0,remaining));
        var divisor = BigInteger.valueOf(duration);
        long expected = BigInteger.valueOf(cost).multiply(BigInteger.valueOf(missing))
                .add(divisor.subtract(BigInteger.ONE)).divide(divisor).longValueExact();
        long actual = RentPrice.quote(cost,duration,remaining);
        assertEquals(expected,actual); assertTrue(actual>=0 && actual<=cost);
    }
}
