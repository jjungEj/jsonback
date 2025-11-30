package com.exceltohtml.dto;

import lombok.Data;
import java.util.List;

@Data
public class JsonlDownloadRequest {
    private List<Long> recordIds;
    private String fileName; // 사용자가 지정한 파일명 (여러 레코드 다운로드 시)
}

