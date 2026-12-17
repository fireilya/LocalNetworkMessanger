package ru.PerminovIlya.LocalNetworkMessanger.configuration;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import ru.PerminovIlya.LocalNetworkMessanger.infrastructure.StorageProperties;

@Configuration
@EnableConfigurationProperties(StorageProperties.class)
public class StorageConfiguration {
}