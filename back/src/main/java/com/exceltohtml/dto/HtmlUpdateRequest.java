package com.exceltohtml.dto;

import lombok.Data;

@Data
public class HtmlUpdateRequest {
    private Long recordId;
    private String htmlContent;
}

