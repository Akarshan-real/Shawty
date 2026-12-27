package io.github.akarshanreal.shawty.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Locale;

public enum Pfp {
    ACE,
    BROOK,
    BUGGY,
    CHOPPA,
    CORAZON,
    DOFI,
    ENEL,
    FRANKY,
    JIMBE,
    LAW,
    LUFFY,
    MERRY,
    NAMI,
    ROBIN,
    ROGER,
    SANJI,
    SHANKS,
    SUNNY,
    USOPP,
    YAMATO,
    ZORO;

    public static final Pfp DEFAULT = LUFFY;

    @JsonValue
    public String toJson() {
        return name().toLowerCase(Locale.ROOT);
    }

    @JsonCreator
    public static Pfp fromJson(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Avatar selection cannot be blank.");
        }
        return Pfp.valueOf(value.trim().toUpperCase(Locale.ROOT));
    }
}
