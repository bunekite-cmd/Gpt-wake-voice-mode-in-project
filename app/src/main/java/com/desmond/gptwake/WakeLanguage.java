package com.desmond.gptwake;

/** Recognition language is independent of the Android display language. */
public enum WakeLanguage {
    ZH_EN("zh-en"), JAPANESE("ja"), POLISH("pl");

    public final String id;

    WakeLanguage(String id) {
        this.id = id;
    }

    public static WakeLanguage fromId(String id) {
        if ("ja".equals(id)) return JAPANESE;
        if ("pl".equals(id)) return POLISH;
        return ZH_EN;
    }
}
