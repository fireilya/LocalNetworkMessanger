package ru.PerminovIlya.LocalNetworkMessanger.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "messenger.storage")
public record StorageProperties(String rootDir) {
}