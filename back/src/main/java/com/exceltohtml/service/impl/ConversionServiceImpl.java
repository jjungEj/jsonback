package com.exceltohtml.service.impl;

import com.exceltohtml.dto.JsonlDownloadRequest;
import com.exceltohtml.entity.ConversionRecord;
import com.exceltohtml.repository.ConversionRecordRepository;
import com.exceltohtml.service.ConversionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ConversionServiceImpl implements ConversionService {

    @Autowired
    private ConversionRecordRepository repository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public ConversionRecord saveConversion(ConversionRecord record) {
        return repository.save(record);
    }

    @Override
    public ConversionRecord updateHtml(Long id, String htmlContent) {
        ConversionRecord record = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("레코드를 찾을 수 없습니다: " + id));
        record.setHtmlContent(htmlContent);
        return repository.save(record);
    }

    @Override
    public String generateJsonl(List<ConversionRecord> records) {
        StringBuilder jsonl = new StringBuilder();
        try {
            for (ConversionRecord record : records) {
                Map<String, Object> jsonObject = new HashMap<>();
                
                // 엑셀 파일의 경우 파일명 그대로 제목으로 사용
                String title = record.getOriginalTitle();
                if (title == null || title.isEmpty()) {
                    // originalTitle이 없으면 파일명에서 확장자 제거한 것을 사용
                    String fileName = record.getFileName();
                    if (fileName != null && !fileName.isEmpty()) {
                        int lastDot = fileName.lastIndexOf('.');
                        title = lastDot > 0 ? fileName.substring(0, lastDot) : fileName;
                    }
                }
                
                jsonObject.put("title", title);
                jsonObject.put("html", record.getHtmlContent());
                jsonObject.put("fileName", record.getFileName());
                
                String jsonLine = objectMapper.writeValueAsString(jsonObject);
                jsonl.append(jsonLine).append("\n");
            }
        } catch (Exception e) {
            throw new RuntimeException("JSONL 생성 중 오류 발생", e);
        }
        return jsonl.toString();
    }

    @Override
    public String mergeJsonlFiles(List<String> jsonlContents) {
        StringBuilder merged = new StringBuilder();
        for (String jsonl : jsonlContents) {
            merged.append(jsonl);
            if (!jsonl.endsWith("\n")) {
                merged.append("\n");
            }
        }
        return merged.toString();
    }

    @Override
    public List<ConversionRecord> getAllRecords() {
        return repository.findAll();
    }

    @Override
    public ConversionRecord getRecordById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RuntimeException("레코드를 찾을 수 없습니다: " + id));
    }

    @Override
    public void deleteRecord(Long id) {
        if (!repository.existsById(id)) {
            throw new RuntimeException("레코드를 찾을 수 없습니다: " + id);
        }
        repository.deleteById(id);
    }
}

