package com.joutio.media.valueobject;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.media.identifier.MediaAssetIdentifier;
import java.time.Instant;
import org.jmolecules.ddd.types.ValueObject;

/** Une ligne dont l'objet n'est plus dans le stockage. */
public record AdminMediaAsset(MediaAssetIdentifier id, String objectKey, String url, AccountIdentifier uploadedBy, long sizeBytes,
                              Instant createdAt) implements ValueObject {}
