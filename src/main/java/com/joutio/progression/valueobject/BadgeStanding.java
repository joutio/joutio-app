package com.joutio.progression.valueobject;

import java.time.Instant;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Où en est un joueur vers un badge : sa progression, plafonnée à la cible, et la date s'il l'a. */
public record BadgeStanding(Badge badge, int progress, @Nullable Instant earnedAt) implements ValueObject {}
