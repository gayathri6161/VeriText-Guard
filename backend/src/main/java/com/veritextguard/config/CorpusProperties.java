package com.veritextguard.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configurable reference corpus bootstrap settings.
 */
@ConfigurationProperties(prefix = "app.corpus")
public record CorpusProperties(
        boolean seedSampleEnabled,
        String sampleDir
) {
}
