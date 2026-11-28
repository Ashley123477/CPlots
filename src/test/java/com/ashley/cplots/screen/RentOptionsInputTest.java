package com.ashley.cplots.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RentOptionsInputTest {
    @Test void malformedAndOverflowingPricesAreRejectedInsteadOfBecomingFree() {
        for(String value:new String[]{"", "price", "1,000", "1e3", "1.5", "NaN", "-1", "9223372036854775808", null})
            invalid(RentOptionsInput.Field.COST,"1",value,"Residential","room","60");
    }
    @Test void malformedAndOverflowingDelaysAreRejectedInsteadOfBecomingImmediate() {
        for(String value:new String[]{"", "delay", "60s", "1.5", "-1", "2147483648", null})
            invalid(RentOptionsInput.Field.RESET,"1","100","Residential","room",value);
    }
    @Test void durationMustRemainFinitePositiveAndRepresentable() {
        for(String value:new String[]{"", "hours", "NaN", "Infinity", "-Infinity", "0", "-1", "1e99", "1e-99", "1000000",null})
            invalid(RentOptionsInput.Field.HOURS,value,"100","Residential","room","60");
    }
    @Test void explicitZeroAndLargestSupportedNumbersAreValid() {
        var free=RentOptionsInput.parse("0.5","0","Residential","","0");
        assertEquals(0,free.cost()); assertEquals(0,free.resetSeconds()); assertEquals(.5f,free.hours());
        String maximumHours=Float.toString(Math.nextDown((float)(Integer.MAX_VALUE/3600d)));
        var maximum=RentOptionsInput.parse(maximumHours,Long.toString(Long.MAX_VALUE),"Residential","room",Integer.toString(Integer.MAX_VALUE));
        assertEquals(Long.MAX_VALUE,maximum.cost()); assertEquals(Integer.MAX_VALUE,maximum.resetSeconds());
        var spaces=RentOptionsInput.parse(" 1.5 "," 123 ","Residential","room"," 60 ");
        assertEquals(1.5f,spaces.hours()); assertEquals(123,spaces.cost()); assertEquals(60,spaces.resetSeconds());
    }
    @Test void invalidTextReferencesCannotProduceAnEditableSubmission() {
        for(String value:new String[]{"", " ", " Residential", "x".repeat(101),null})
            invalid(RentOptionsInput.Field.TYPE,"1","100",value,"room","60");
        for(String value:new String[]{" ", "room ", " room", "x".repeat(101),null})
            invalid(RentOptionsInput.Field.KEY,"1","100","Residential",value,"60");
    }
    private static void invalid(RentOptionsInput.Field field,String hours,String cost,String type,String key,String reset) {
        var error=assertThrows(RentOptionsInput.Invalid.class,()->RentOptionsInput.parse(hours,cost,type,key,reset));
        assertEquals(field,error.field()); assertFalse(error.getMessage().isBlank());
    }
}
