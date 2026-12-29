package com.joutio.media.event;

import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive au stockage des images. */
public sealed interface MediaEvent extends DomainEvent {

    String objectKey();

    record MediaObjectDeleted(String objectKey) implements MediaEvent {}
}
