package com.agil.presences.statistics;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Paramètres des statistiques. Le seuil reste provisoire (Q-04). */
@ConfigurationProperties(prefix = "app.statistics")
public record StatisticsProperties(@DefaultValue("20") int absenceThreshold) {
}
