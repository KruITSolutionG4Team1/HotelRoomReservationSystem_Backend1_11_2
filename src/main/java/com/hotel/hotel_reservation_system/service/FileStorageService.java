package com.hotel.hotel_reservation_system.service;

import org.springframework.web.multipart.MultipartFile;

public interface FileStorageService {

    boolean isConfigured();

    String uploadImage(MultipartFile file, String folder);

    void deleteByUrl(String url);
}
