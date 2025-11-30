package com.exceltohtml.service;

import com.exceltohtml.dto.HtmlUpdateRequest;
import com.exceltohtml.dto.JsonlDownloadRequest;
import com.exceltohtml.entity.ConversionRecord;

import java.util.List;

public interface ConversionService {
    ConversionRecord saveConversion(ConversionRecord record);
    ConversionRecord updateHtml(Long id, String htmlContent);
    String generateJsonl(List<ConversionRecord> records);
    String mergeJsonlFiles(List<String> jsonlContents);
    List<ConversionRecord> getAllRecords();
    ConversionRecord getRecordById(Long id);
    void deleteRecord(Long id);
}

