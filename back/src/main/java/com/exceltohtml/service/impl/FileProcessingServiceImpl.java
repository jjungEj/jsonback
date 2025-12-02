package com.exceltohtml.service.impl;

import com.exceltohtml.dto.FileUploadResponse;
import com.exceltohtml.service.FileProcessingService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class FileProcessingServiceImpl implements FileProcessingService {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final DataFormatter dataFormatter = new DataFormatter();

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
            String html = excelToHtml(workbook, sheet);
            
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

    private String excelToHtml(Workbook workbook, Sheet sheet) {
        StringBuilder html = new StringBuilder();
        html.append("<table style='border-collapse:collapse;table-layout:fixed;width:100%;border:1px solid #ccc'>\n");

        FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
        Map<String, CellRangeAddress> topLeftMergedMap = collectMergedRegions(sheet);
        Set<String> cellsToSkip = calculateMergedRegionSkipSet(topLeftMergedMap);

        int firstRowNum = sheet.getFirstRowNum();
        int lastRowNum = sheet.getLastRowNum();

        for (int rowNum = firstRowNum; rowNum <= lastRowNum; rowNum++) {
            Row row = sheet.getRow(rowNum);
            html.append("<tr>\n");
            if (row == null) {
                html.append("<td style='border:1px solid #ccc;padding:4px;min-width:40px'>&nbsp;</td>\n");
                html.append("</tr>\n");
                continue;
            }

            int firstCellNum = Math.max(row.getFirstCellNum(), 0);
            int lastCellNum = row.getLastCellNum();
            if (lastCellNum < 0) {
                html.append("</tr>\n");
                continue;
            }

            for (int cellNum = firstCellNum; cellNum < lastCellNum; cellNum++) {
                String key = cellKey(rowNum, cellNum);
                if (cellsToSkip.contains(key)) {
                    continue;
                }

                Cell cell = row.getCell(cellNum);
                CellRangeAddress mergedRegion = topLeftMergedMap.get(key);

                html.append("<td");
                if (mergedRegion != null) {
                    int rowspan = mergedRegion.getLastRow() - mergedRegion.getFirstRow() + 1;
                    int colspan = mergedRegion.getLastColumn() - mergedRegion.getFirstColumn() + 1;
                    if (rowspan > 1) {
                        html.append(" rowspan='").append(rowspan).append("'");
                    }
                    if (colspan > 1) {
                        html.append(" colspan='").append(colspan).append("'");
                    }
                }

                String cellStyle = buildCellStyle(cell, workbook);
                if (!cellStyle.isEmpty()) {
                    html.append(" style='").append(cellStyle).append("'");
                }

                html.append(">");
                String cellValue = getFormattedCellValue(cell, evaluator);
                html.append(cellValue.isEmpty() ? "&nbsp;" : escapeHtml(cellValue));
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

    private String getFormattedCellValue(Cell cell, FormulaEvaluator evaluator) {
        if (cell == null) {
            return "";
        }
        try {
            return dataFormatter.formatCellValue(cell, evaluator);
        } catch (Exception e) {
            return cell.toString();
        }
    }

    private Map<String, CellRangeAddress> collectMergedRegions(Sheet sheet) {
        Map<String, CellRangeAddress> mergedRegions = new HashMap<>();
        for (int i = 0; i < sheet.getNumMergedRegions(); i++) {
            CellRangeAddress region = sheet.getMergedRegion(i);
            mergedRegions.put(cellKey(region.getFirstRow(), region.getFirstColumn()), region);
        }
        return mergedRegions;
    }

    private Set<String> calculateMergedRegionSkipSet(Map<String, CellRangeAddress> topLeftMergedMap) {
        Set<String> skipSet = new HashSet<>();
        for (CellRangeAddress region : topLeftMergedMap.values()) {
            for (int row = region.getFirstRow(); row <= region.getLastRow(); row++) {
                for (int col = region.getFirstColumn(); col <= region.getLastColumn(); col++) {
                    if (row == region.getFirstRow() && col == region.getFirstColumn()) {
                        continue;
                    }
                    skipSet.add(cellKey(row, col));
                }
            }
        }
        return skipSet;
    }

    private String cellKey(int row, int col) {
        return row + "_" + col;
    }

    private String buildCellStyle(Cell cell, Workbook workbook) {
        List<String> styles = new ArrayList<>();
        styles.add("border:1px solid #ccc");
        styles.add("padding:4px");
        styles.add("min-width:40px");

        if (cell == null) {
            return String.join(";", styles);
        }

        CellStyle cellStyle = cell.getCellStyle();
        if (cellStyle != null) {
            HorizontalAlignment alignment = cellStyle.getAlignment();
            if (alignment != null) {
                styles.add("text-align:" + horizontalAlignmentToCss(alignment));
            }

            VerticalAlignment verticalAlignment = cellStyle.getVerticalAlignment();
            if (verticalAlignment != null) {
                styles.add("vertical-align:" + verticalAlignmentToCss(verticalAlignment));
            }

            if (cellStyle instanceof XSSFCellStyle) {
                XSSFCellStyle xssfCellStyle = (XSSFCellStyle) cellStyle;
                XSSFColor fillColor = xssfCellStyle.getFillForegroundColorColor();
                if (fillColor != null && cellStyle.getFillPattern() != FillPatternType.NO_FILL) {
                    String fillHex = toHex(fillColor);
                    if (fillHex != null) {
                        styles.add("background-color:" + fillHex);
                    }
                }
            }

            Font font = workbook.getFontAt(cellStyle.getFontIndexAsInt());
            if (font != null) {
                if (font.getBold()) {
                    styles.add("font-weight:600");
                }
                if (font.getItalic()) {
                    styles.add("font-style:italic");
                }
                styles.add("font-size:" + font.getFontHeightInPoints() + "pt");

                if (font instanceof XSSFFont) {
                    XSSFColor fontColor = ((XSSFFont) font).getXSSFColor();
                    String colorHex = toHex(fontColor);
                    if (colorHex != null) {
                        styles.add("color:" + colorHex);
                    }
                }
            }
        }

        return String.join(";", styles);
    }

    private String horizontalAlignmentToCss(HorizontalAlignment alignment) {
        switch (alignment) {
            case CENTER:
                return "center";
            case RIGHT:
                return "right";
            case JUSTIFY:
            case FILL:
                return "justify";
            default:
                return "left";
        }
    }

    private String verticalAlignmentToCss(VerticalAlignment alignment) {
        switch (alignment) {
            case TOP:
                return "top";
            case BOTTOM:
                return "bottom";
            default:
                return "middle";
        }
    }

    private String toHex(XSSFColor color) {
        if (color == null) {
            return null;
        }
        byte[] argb = color.getARGB();
        if (argb == null || argb.length < 4) {
            return null;
        }
        return String.format("#%02X%02X%02X", argb[1], argb[2], argb[3]);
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

