package com.exceltohtml.dto;

import lombok.Data;

@Data
public class FileUploadResponse {
    private String fileName;
    private String fileType;
    private String title;
    private String htmlContent;
    private Long recordId;
}

