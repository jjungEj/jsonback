package com.exceltohtml.service;

import com.exceltohtml.dto.FileUploadResponse;
import org.springframework.web.multipart.MultipartFile;

public interface FileProcessingService {
    FileUploadResponse processFile(MultipartFile file) throws Exception;
}

