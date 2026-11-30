package com.flameforge.albionmastery.weapon.source;

import javax.annotation.Nullable;

/**
 * 闸门对一个来源的判断结果。
 *
 * @param rule       对应的规则
 * @param state      没装 / 启用 / 装了但不支持
 * @param reason     不支持的原因，其余两态为 {@link Reason#NONE}
 * @param rawVersion 加载器报的版本串，没装为 null
 * @param version    规范化后的版本，认不出为 null
 * @param tier       启用时所在的版本档，见 {@link SourceRule#tierOf}
 */
public record SourceStatus(SourceRule rule, State state, Reason reason, @Nullable String rawVersion,
                           @Nullable SourceVersion version, @Nullable String tier) {

    public enum State {
        ABSENT,
        ENABLED,
        UNSUPPORTED
    }

    public enum Reason {
        NONE,
        /** 版本串里取不出数字段。 */
        VERSION_UNREADABLE,
        /** 版本在支持范围外。 */
        OUT_OF_RANGE,
        /** 探测类缺失：同 modid 的别的模组，或差太远的旧版。 */
        PROBE_MISSING
    }

    public boolean enabled() {
        return state == State.ENABLED;
    }

    public boolean unsupported() {
        return state == State.UNSUPPORTED;
    }
}
