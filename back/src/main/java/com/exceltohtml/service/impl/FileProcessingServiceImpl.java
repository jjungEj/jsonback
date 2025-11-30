package com.exceltohtml.service.impl;

import com.exceltohtml.dto.FileUploadResponse;
import com.exceltohtml.service.FileProcessingService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class FileProcessingServiceImpl implements FileProcessingService {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public FileUploadResponse processFile(MultipartFile file) throws Exception {
        String fileName = file.getOriginalFilename();
        String fileExtension = getFileExtension(fileName);

        FileUploadResponse response = new FileUploadResponse();
        response.setFileName(fileName);
        response.setFileType(fileExtension);

        switch (fileExtension.toLowerCase()) {
            case "xlsx":
                return processExcelFile(file, response);
            case "csv":
                return processCsvFile(file, response);
            case "json":
                return processJsonFile(file, response);
            default:
                throw new IllegalArgumentException("지원하지 않는 파일 형식입니다: " + fileExtension);
        }
    }

    private FileUploadResponse processExcelFile(MultipartFile file, FileUploadResponse response) throws Exception {
        try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {
            Sheet sheet = workbook.getSheetAt(0);
            String fileName = file.getOriginalFilename();
            // 엑셀 파일은 파일명 그대로 제목으로 사용 (확장자 제거)
            String title = fileNameToTitle(fileName);
            String html = excelToHtml(sheet);
            
            response.setTitle(title);
            response.setHtmlContent(html);
            return response;
        }
    }

    private FileUploadResponse processCsvFile(MultipartFile file, FileUploadResponse response) throws Exception {
        List<List<String>> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), "UTF-8"))) {
            String line;
            while ((line = reader.readLine()) != null) {
                List<String> cells = parseCsvLine(line);
                rows.add(cells);
            }
        }
        
        String fileName = file.getOriginalFilename();
        String title = fileNameToTitle(fileName);
        String html = csvToHtml(rows);
        
        response.setTitle(title);
        response.setHtmlContent(html);
        return response;
    }

    private FileUploadResponse processJsonFile(MultipartFile file, FileUploadResponse response) throws Exception {
        JsonNode rootNode = objectMapper.readTree(file.getInputStream());
        
        // predict 필드 추출
        String predictContent = "";
        if (rootNode.has("predict")) {
            predictContent = rootNode.get("predict").asText();
        }
        
        // image_filepath에서 png 포함 부분 추출하여 제목으로 사용
        String title = "";
        if (rootNode.has("image_filepath")) {
            String imagePath = rootNode.get("image_filepath").asText();
            title = extractPngTitle(imagePath);
        }
        
        // predict 내용을 HTML로 변환 (이미 HTML이거나 텍스트일 수 있음)
        String html = predictContent;
        if (!html.trim().startsWith("<")) {
            // HTML이 아니면 텍스트를 HTML로 변환
            html = "<div>" + html.replace("\n", "<br>") + "</div>";
        }
        
        response.setTitle(title);
        response.setHtmlContent(html);
        return response;
    }

    private String excelToHtml(Sheet sheet) {
        StringBuilder html = new StringBuilder();
        html.append("<table border='1' cellpadding='5' cellspacing='0'>\n");
        
        int firstRowNum = sheet.getFirstRowNum();
        int lastRowNum = sheet.getLastRowNum();
        
        for (int rowNum = firstRowNum; rowNum <= lastRowNum; rowNum++) {
            Row row = sheet.getRow(rowNum);
            if (row == null) continue;
            
            html.append("<tr>\n");
            
            int firstCellNum = row.getFirstCellNum();
            int lastCellNum = row.getLastCellNum();
            
            for (int cellNum = firstCellNum; cellNum < lastCellNum; cellNum++) {
                Cell cell = row.getCell(cellNum);
                html.append("<td>");
                
                if (cell != null) {
                    String cellValue = getCellValueAsString(cell);
                    html.append(escapeHtml(cellValue));
                }
                
                html.append("</td>\n");
            }
            
            html.append("</tr>\n");
        }
        
        html.append("</table>");
        return html.toString();
    }

    private String csvToHtml(List<List<String>> rows) {
        StringBuilder html = new StringBuilder();
        html.append("<table border='1' cellpadding='5' cellspacing='0'>\n");
        
        for (List<String> row : rows) {
            html.append("<tr>\n");
            for (String cell : row) {
                html.append("<td>").append(escapeHtml(cell)).append("</td>\n");
            }
            html.append("</tr>\n");
        }
        
        html.append("</table>");
        return html.toString();
    }

    private String getCellValueAsString(Cell cell) {
        switch (cell.getCellType()) {
            case STRING:
                return cell.getStringCellValue();
            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) {
                    return cell.getDateCellValue().toString();
                } else {
                    return String.valueOf(cell.getNumericCellValue());
                }
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            case FORMULA:
                return cell.getCellFormula();
            default:
                return "";
        }
    }

    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;")
                   .replace("'", "&#39;");
    }

    private List<String> parseCsvLine(String line) {
        List<String> cells = new ArrayList<>();
        boolean inQuotes = false;
        StringBuilder currentCell = new StringBuilder();
        
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                cells.add(currentCell.toString());
                currentCell = new StringBuilder();
            } else {
                currentCell.append(c);
            }
        }
        cells.add(currentCell.toString());
        
        return cells;
    }

    private String fileNameToTitle(String fileName) {
        if (fileName == null) return "";
        int lastDot = fileName.lastIndexOf('.');
        return lastDot > 0 ? fileName.substring(0, lastDot) : fileName;
    }

    private String extractPngTitle(String imagePath) {
        if (imagePath == null) return "";
        Pattern pattern = Pattern.compile("([^/\\\\]+)\\.png", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(imagePath);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return "";
    }

    private String getFileExtension(String fileName) {
        if (fileName == null) return "";
        int lastDot = fileName.lastIndexOf('.');
        return lastDot > 0 ? fileName.substring(lastDot + 1) : "";
    }
}

