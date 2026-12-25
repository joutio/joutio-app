package com.joutio.media.valueobject;

import java.util.List;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

public record AdminMediaObjects(List<AdminMediaObject> objects, @Nullable String nextCursor) implements ValueObject {}
