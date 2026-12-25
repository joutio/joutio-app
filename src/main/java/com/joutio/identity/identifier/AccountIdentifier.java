package com.joutio.identity.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record AccountIdentifier(UUID id) implements Identifier {}
