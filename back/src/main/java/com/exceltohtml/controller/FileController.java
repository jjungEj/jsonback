package com.exceltohtml.controller;

import com.exceltohtml.dto.FileUploadResponse;
import com.exceltohtml.dto.HtmlUpdateRequest;
import com.exceltohtml.dto.JsonlDownloadRequest;
import com.exceltohtml.entity.ConversionRecord;
import com.exceltohtml.service.ConversionService;
import com.exceltohtml.service.FileProcessingService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/files")
@CrossOrigin(origins = "http://localhost:3000")
public class FileController {

    @Autowired
    private FileProcessingService fileProcessingService;

    @Autowired
    private ConversionService conversionService;

    @PostMapping("/upload")
    public ResponseEntity<FileUploadResponse> uploadFile(@RequestParam("file") MultipartFile file) {
        try {
            FileUploadResponse response = fileProcessingService.processFile(file);
            
            // DB에 저장
            ConversionRecord record = new ConversionRecord();
            record.setFileName(response.getFileName());
            record.setFileType(response.getFileType());
            record.setOriginalTitle(response.getTitle());
            record.setHtmlContent(response.getHtmlContent());
            
            ConversionRecord savedRecord = conversionService.saveConversion(record);
            response.setRecordId(savedRecord.getId());
            
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(null);
        }
    }

    @PutMapping("/update-html")
    public ResponseEntity<ConversionRecord> updateHtml(@RequestBody HtmlUpdateRequest request) {
        try {
            ConversionRecord updated = conversionService.updateHtml(
                    request.getRecordId(), 
                    request.getHtmlContent()
            );
            return ResponseEntity.ok(updated);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/records")
    public ResponseEntity<List<ConversionRecord>> getAllRecords() {
        try {
            List<ConversionRecord> records = conversionService.getAllRecords();
            return ResponseEntity.ok(records);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/records/{id}")
    public ResponseEntity<ConversionRecord> getRecord(@PathVariable Long id) {
        try {
            ConversionRecord record = conversionService.getRecordById(id);
            return ResponseEntity.ok(record);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @DeleteMapping("/records/{id}")
    public ResponseEntity<Void> deleteRecord(@PathVariable Long id) {
        try {
            conversionService.deleteRecord(id);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    @PostMapping("/download-jsonl")
    public ResponseEntity<byte[]> downloadJsonl(@RequestBody JsonlDownloadRequest request) {
        try {
            List<ConversionRecord> records = request.getRecordIds().stream()
                    .map(id -> conversionService.getRecordById(id))
                    .collect(Collectors.toList());
            
            String jsonl = conversionService.generateJsonl(records);
            
            // 파일명 결정
            String fileName;
            if (records.size() == 1) {
                // 단일 레코드: 원본 제목 사용
                ConversionRecord record = records.get(0);
                String title = record.getOriginalTitle();
                if (title == null || title.isEmpty()) {
                    // originalTitle이 없으면 파일명에서 확장자 제거
                    String file = record.getFileName();
                    if (file != null && !file.isEmpty()) {
                        int lastDot = file.lastIndexOf('.');
                        title = lastDot > 0 ? file.substring(0, lastDot) : file;
                    } else {
                        title = "converted";
                    }
                }
                fileName = title + ".jsonl";
            } else {
                // 여러 레코드: 사용자가 지정한 파일명 사용, 없으면 merged
                if (request.getFileName() != null && !request.getFileName().isEmpty()) {
                    fileName = request.getFileName() + ".jsonl";
                } else {
                    fileName = "merged.jsonl";
                }
            }
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
            
            try {
                String encodedFileName = java.net.URLEncoder.encode(fileName, StandardCharsets.UTF_8.name())
                        .replace("+", "%20");
                String asciiFallback = ensureAsciiFallback(fileName);
                String contentDisposition = String.format(
                        "attachment; filename=\"%s\"; filename*=UTF-8''%s",
                        asciiFallback,
                        encodedFileName);
                headers.add(HttpHeaders.CONTENT_DISPOSITION, contentDisposition);
            } catch (Exception e) {
                headers.setContentDispositionFormData("attachment", "download.jsonl");
            }
            
            return ResponseEntity.ok()
                    .headers(headers)
                    .body(jsonl.getBytes("UTF-8"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PostMapping("/merge-jsonl")
    public ResponseEntity<byte[]> mergeJsonlFiles(@RequestBody List<String> jsonlContents) {
        try {
            String merged = conversionService.mergeJsonlFiles(jsonlContents);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
            headers.setContentDispositionFormData("attachment", "merged.jsonl");
            
            return ResponseEntity.ok()
                    .headers(headers)
                    .body(merged.getBytes("UTF-8"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    private String ensureAsciiFallback(String fileName) {
        StringBuilder ascii = new StringBuilder();
        for (char c : fileName.toCharArray()) {
            if (c <= 127 && c != '"' && c != '\\') {
                ascii.append(c);
            } else {
                ascii.append('_');
            }
        }
        return ascii.length() > 0 ? ascii.toString() : "download.jsonl";
    }
}

