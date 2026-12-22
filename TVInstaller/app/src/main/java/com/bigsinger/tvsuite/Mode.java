package com.bigsinger.tvsuite;

enum Mode {
    SAMBA, WEB, GITHUB;

    static Mode restore(String saved) {
        for (Mode mode : values()) {
            if (mode.name().equals(saved)) return mode;
        }
        return SAMBA;
    }
}
