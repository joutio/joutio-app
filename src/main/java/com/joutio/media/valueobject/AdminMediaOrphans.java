package com.joutio.media.valueobject;

import java.util.List;
import org.jmolecules.ddd.types.ValueObject;

public record AdminMediaOrphans(List<AdminMediaObject> objects, List<AdminMediaAsset> assets) implements ValueObject {}
