package com.joutio.presence.configuration;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param grace        une coupure plus courte ne se voit pas : le client se reconnecte en 1 à 5 s
 * @param closingDelay le temps laissé aux derniers signaux avant de fermer les connexions d'un compte
 */
@ConfigurationProperties("joutio.presence")
public record PresenceProperties(@DefaultValue("10s") Duration grace, @DefaultValue("1s") Duration closingDelay) {}
