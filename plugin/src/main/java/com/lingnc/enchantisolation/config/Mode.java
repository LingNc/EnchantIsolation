package com.lingnc.enchantisolation.config;

public enum Mode {
    MIXED,
    STRICT;

    public static Mode fromConfig(String value) {
        if (value == null) {
            return MIXED;
        }
        try {
            return Mode.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return MIXED;
        }
    }
}
