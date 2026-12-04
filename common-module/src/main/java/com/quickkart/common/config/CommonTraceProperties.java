package com.quickkart.common.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Externalized HTTP trace settings bound from application-common.yaml and service application.yaml.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "quickkart.trace")
public class CommonTraceProperties {

    private boolean enabled;
    private String headerName;
    private int idLength;
    private List<String> quietLogPrefixes = new ArrayList<>();
}
