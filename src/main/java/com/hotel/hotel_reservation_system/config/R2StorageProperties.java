package com.hotel.hotel_reservation_system.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.storage.r2")
public class R2StorageProperties {
    private String accountId;
    private String accessKey;
    private String secretKey;
    private String bucket;
    private String endpoint;
    private String publicUrl;
    private long maxFileSize = 5_242_880L;
}
