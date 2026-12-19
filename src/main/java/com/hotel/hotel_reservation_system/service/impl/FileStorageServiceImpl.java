package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.config.R2StorageProperties;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ServiceUnavailableException;
import com.hotel.hotel_reservation_system.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.net.URI;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FileStorageServiceImpl implements FileStorageService {

    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", "jpg",
            "image/jpg", "jpg",
            "image/png", "png",
            "image/webp", "webp"
    );

    private final R2StorageProperties properties;
    private volatile S3Client client;

    @Override
    public boolean isConfigured() {
        return hasText(properties.getEndpoint())
                && hasText(properties.getAccessKey())
                && hasText(properties.getSecretKey())
                && hasText(properties.getBucket())
                && hasText(properties.getPublicUrl());
    }

    @Override
    public String uploadImage(MultipartFile file, String folder) {
        S3Client s3 = requireClient();
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Image file is required");
        }
        if (file.getSize() > properties.getMaxFileSize()) {
            throw new BadRequestException("Image file exceeds max size of " + properties.getMaxFileSize() + " bytes");
        }
        String contentType = normalizeContentType(file.getContentType());
        String extension = EXTENSIONS.get(contentType);
        if (extension == null) {
            throw new BadRequestException("Only JPG, PNG, and WEBP images are allowed");
        }

        String key = sanitizeFolder(folder) + "/" + UUID.randomUUID() + "." + extension;
        try {
            s3.putObject(PutObjectRequest.builder()
                            .bucket(properties.getBucket().trim())
                            .key(key)
                            .contentType(contentType.startsWith("image/jpg") ? "image/jpeg" : contentType)
                            .build(),
                    RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
        } catch (IOException e) {
            throw new BadRequestException("Unable to read uploaded image");
        } catch (RuntimeException e) {
            throw new ServiceUnavailableException("Image upload failed");
        }
        return publicBaseUrl() + "/" + key;
    }

    @Override
    public void deleteByUrl(String url) {
        if (!isConfigured() || !StringUtils.hasText(url)) {
            return;
        }
        String base = publicBaseUrl();
        String trimmed = url.trim();
        if (!trimmed.startsWith(base + "/")) {
            return;
        }
        String key = trimmed.substring(base.length() + 1);
        if (!StringUtils.hasText(key)) {
            return;
        }
        try {
            requireClient().deleteObject(DeleteObjectRequest.builder()
                    .bucket(properties.getBucket().trim())
                    .key(key)
                    .build());
        } catch (RuntimeException ignored) {
            // best-effort cleanup; DB record is already removed by caller transaction
        }
    }

    @PreDestroy
    void close() {
        S3Client existing = client;
        if (existing != null) {
            existing.close();
        }
    }

    private S3Client requireClient() {
        if (!isConfigured()) {
            throw new ServiceUnavailableException("Image storage is not configured");
        }
        S3Client existing = client;
        if (existing != null) {
            return existing;
        }
        synchronized (this) {
            if (client == null) {
                String endpoint = properties.getEndpoint().trim();
                try {
                    client = S3Client.builder()
                            .endpointOverride(URI.create(endpoint))
                            .credentialsProvider(StaticCredentialsProvider.create(
                                    AwsBasicCredentials.create(properties.getAccessKey().trim(), properties.getSecretKey().trim())))
                            .region(Region.of("auto"))
                            .serviceConfiguration(S3Configuration.builder()
                                    .pathStyleAccessEnabled(true)
                                    .build())
                            .build();
                } catch (RuntimeException e) {
                    throw new ServiceUnavailableException("Image storage is not configured correctly");
                }
            }
            return client;
        }
    }

    private String sanitizeFolder(String folder) {
        String value = StringUtils.hasText(folder) ? folder.trim().toLowerCase(Locale.ROOT) : "images";
        String cleaned = value.replaceAll("[^a-z0-9/_-]", "-").replaceAll("-+", "-");
        while (cleaned.startsWith("/")) cleaned = cleaned.substring(1);
        while (cleaned.endsWith("/")) cleaned = cleaned.substring(0, cleaned.length() - 1);
        return StringUtils.hasText(cleaned) ? cleaned : "images";
    }

    private String normalizeContentType(String contentType) {
        if (contentType == null) {
            return "";
        }
        String normalized = contentType.trim().toLowerCase(Locale.ROOT);
        int semi = normalized.indexOf(';');
        return semi >= 0 ? normalized.substring(0, semi).trim() : normalized;
    }

    private String publicBaseUrl() {
        String base = properties.getPublicUrl();
        if (!hasText(base)) {
            throw new ServiceUnavailableException("Image storage public URL is not configured");
        }
        String trimmed = base.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        try {
            URI uri = URI.create(trimmed);
            if (uri.getScheme() == null || uri.getHost() == null) {
                throw new ServiceUnavailableException("Image storage public URL is invalid");
            }
        } catch (IllegalArgumentException e) {
            throw new ServiceUnavailableException("Image storage public URL is invalid");
        }
        return trimmed;
    }

    private boolean hasText(String value) {
        return StringUtils.hasText(value);
    }
}
