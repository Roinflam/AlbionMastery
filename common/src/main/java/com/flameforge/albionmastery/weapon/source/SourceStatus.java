package com.flameforge.albionmastery.weapon.source;

import javax.annotation.Nullable;

public record SourceStatus(SourceRule rule, State state, Reason reason, @Nullable String rawVersion,
                           @Nullable SourceVersion version, @Nullable String tier) {

    public enum State {
        ABSENT,
        ENABLED,
        UNSUPPORTED
    }

    public enum Reason {
        NONE,
        VERSION_UNREADABLE,
        OUT_OF_RANGE,
        // 同 modid 的别的模组，或差太远的旧版
        PROBE_MISSING
    }

    public boolean enabled() {
        return state == State.ENABLED;
    }

    public boolean unsupported() {
        return state == State.UNSUPPORTED;
    }
}
