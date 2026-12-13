package com.flameforge.albionmastery.weapon.source;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;

import java.util.List;

public record KillXpGroup(List<ResolvedWeapon> weapons, double ratio) {
}
