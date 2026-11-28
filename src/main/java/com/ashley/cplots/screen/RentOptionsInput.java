package com.ashley.cplots.screen;

import com.ashley.cplots.api.util.helper.*;

/** Validates one complete editor submission before any fields or server state are changed. */
public final class RentOptionsInput {
    private RentOptionsInput() {}
    public enum Field { HOURS, COST, RESET, TYPE, KEY }
    public record Values(float hours,long cost,String type,String key,int resetSeconds) {}
    public static final class Invalid extends IllegalArgumentException {
        private final Field field;
        private Invalid(Field field,String message) { super(message); this.field=field; }
        public Field field() { return field; }
    }
    public static Values parse(String hoursText,String costText,String type,String key,String resetText) {
        float hours;
        try { hours=Float.parseFloat(number(hoursText)); }
        catch(NumberFormatException error) { throw hoursError(); }
        if(!RentDuration.validHours(hours)) throw hoursError();
        long cost;
        try { cost=Long.parseLong(number(costText)); }
        catch(NumberFormatException error) { throw costError(); }
        if(cost<0) throw costError();
        int reset;
        try { reset=Integer.parseInt(number(resetText)); }
        catch(NumberFormatException error) { throw resetError(); }
        if(reset<0) throw resetError();
        if(!RentType.valid(type)) throw new Invalid(Field.TYPE,"Rent type must be nonblank, trimmed and at most " + RentType.MAX_LENGTH + " characters.");
        if(!PlotKey.validReference(key)) throw new Invalid(Field.KEY,"Plot key must be empty or a trimmed name of at most " + PlotKey.MAX_LENGTH + " characters. Repair the saved key before applying options.");
        return new Values(hours,cost,type,key,reset);
    }
    private static String number(String text) { return text==null ? "" : text.trim(); }
    private static Invalid hoursError() { return new Invalid(Field.HOURS,"Rent hours must be positive, finite and within the supported duration."); }
    private static Invalid costError() { return new Invalid(Field.COST,"Price must be a whole number from 0 to " + Long.MAX_VALUE + "."); }
    private static Invalid resetError() { return new Invalid(Field.RESET,"Reset delay must be a whole number from 0 to " + Integer.MAX_VALUE + " seconds."); }
}
