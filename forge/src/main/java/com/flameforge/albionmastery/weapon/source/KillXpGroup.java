package com.flameforge.albionmastery.weapon.source;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;

import java.util.List;

/** 击杀经验的一组武器，组内每件都拿 {@code ratio} 倍的经验。 */
public record KillXpGroup(List<ResolvedWeapon> weapons, double ratio) {
}
