package com.pbread.common.util;

import com.github.f4b6a3.uuid.UuidCreator;

import java.util.UUID;

public final class UuidV7Generator {

    private UuidV7Generator() {
    }

    public static UUID nextId() {
        return UuidCreator.getTimeOrderedEpoch();
    }
}
