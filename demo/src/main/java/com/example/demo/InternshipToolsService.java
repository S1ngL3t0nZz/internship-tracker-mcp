package com.example.demo;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.apache.poi.common.usermodel.HyperlinkType;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.jsoup.Jsoup;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class InternshipToolsService {

    private final InternshipRepository repository;
    private final ObjectMapper mapper = new ObjectMapper();

    private static final Path EXCEL_PATH = Path.of("C:/Users/BenLee/projects/internship-tracker/demo/data/internships.xlsx");
    private static final String[] STATUS_OPTIONS = { "NEW", "APPLIED", "INTERVIEW", "SKIPPED" };
    private static final List<String> GREENHOUSE_BOARDS = List.of("moneylion", "grab");
    private static final List<String> LEVER_BOARDS = List.of("storehub", "setel");

    public InternshipToolsService(InternshipRepository repository) {
        this.repository = repository;
    }

    @Tool(description = "Export all tracked internships to internships.xlsx with a built-in Status dropdown list (NEW, APPLIED, INTERVIEW, SKIPPED).")
    public String exportToExcel() {
        return writeExcelFile();
    }

    private String writeExcelFile() {
        try {
            List<Internship> all = repository.findAllByOrderByFoundDateDesc();
            Files.createDirectories(EXCEL_PATH.getParent());

            try (Workbook workbook = new XSSFWorkbook()) {
                Sheet sheet = workbook.createSheet("Internships");
                CreationHelper helper = workbook.getCreationHelper();

                // Header style
                CellStyle headerStyle = workbook.createCellStyle();
                Font headerFont = workbook.createFont();
                headerFont.setBold(true);
                headerStyle.setFont(headerFont);
                headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
                headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

                // Hyperlink style
                CellStyle linkStyle = workbook.createCellStyle();
                Font linkFont = workbook.createFont();
                linkFont.setUnderline(Font.U_SINGLE);
                linkFont.setColor(IndexedColors.BLUE.getIndex());
                linkStyle.setFont(linkFont);

                String[] headers = { "ID", "Status", "Company", "Title", "Location", "URL" };
                Row headerRow = sheet.createRow(0);
                for (int c = 0; c < headers.length; c++) {
                    Cell cell = headerRow.createCell(c);
                    cell.setCellValue(headers[c]);
                    cell.setCellStyle(headerStyle);
                }

                int rowIdx = 1;
                for (Internship j : all) {
                    Row row = sheet.createRow(rowIdx++);
                    row.createCell(0).setCellValue(j.getId() != null ? j.getId() : 0);
                    row.createCell(1).setCellValue(j.getStatus() != null ? j.getStatus() : "NEW");
                    row.createCell(2).setCellValue(j.getCompany() != null ? j.getCompany() : "");
                    row.createCell(3).setCellValue(j.getTitle() != null ? j.getTitle() : "");
                    row.createCell(4).setCellValue(j.getLocation() != null ? j.getLocation() : "");

                    Cell urlCell = row.createCell(5);
                    String url = j.getUrl() != null ? j.getUrl() : "";
                    urlCell.setCellValue(url);
                    if (url.startsWith("http://") || url.startsWith("https://")) {
                        Hyperlink link = helper.createHyperlink(HyperlinkType.URL);
                        link.setAddress(url);
                        urlCell.setHyperlink(link);
                        urlCell.setCellStyle(linkStyle);
                    }
                }

                // Add Data Validation dropdown on Status column (Column B, rows 2..1000)
                DataValidationHelper dvHelper = sheet.getDataValidationHelper();
                DataValidationConstraint dvConstraint = dvHelper.createExplicitListConstraint(STATUS_OPTIONS);
                int lastRow = Math.max(all.size() + 50, 500);
                CellRangeAddressList addressList = new CellRangeAddressList(1, lastRow, 1, 1);
                DataValidation validation = dvHelper.createValidation(dvConstraint, addressList);
                validation.setShowErrorBox(true);
                sheet.addValidationData(validation);

                // Freeze header & enable filter
                sheet.createFreezePane(0, 1);
                if (!all.isEmpty()) {
                    sheet.setAutoFilter(new CellRangeAddress(0, all.size(), 0, headers.length - 1));
                }

                // Sensible column widths
                sheet.setColumnWidth(0, 8 * 256);
                sheet.setColumnWidth(1, 14 * 256);
                sheet.setColumnWidth(2, 30 * 256);
                sheet.setColumnWidth(3, 44 * 256);
                sheet.setColumnWidth(4, 20 * 256);
                sheet.setColumnWidth(5, 55 * 256);

                try (OutputStream out = Files.newOutputStream(EXCEL_PATH)) {
                    workbook.write(out);
                }
            }
            return "Exported " + all.size() + " internships with Status dropdown to " + EXCEL_PATH;
        } catch (Exception e) {
            return "Failed to export Excel (if internships.xlsx is open in Excel, close it first): " + e.getMessage();
        }
    }

    @Tool(description = "Read manual status changes (e.g. NEW -> APPLIED) from internships.xlsx and update the H2 database.")
    public String syncFromExcel() {
        if (!Files.exists(EXCEL_PATH)) {
            return "No Excel file found to sync.";
        }

        int updatedCount = 0;
        DataFormatter formatter = new DataFormatter();
        try (InputStream in = Files.newInputStream(EXCEL_PATH);
             Workbook workbook = new XSSFWorkbook(in)) {

            Sheet sheet = workbook.getSheetAt(0);
            for (int i = 1; i <= sheet.getLastRowNum(); i++) { // Skip header row
                Row row = sheet.getRow(i);
                if (row == null) {
                    continue;
                }

                String idStr = formatter.formatCellValue(row.getCell(0)).trim();
                String excelStatus = formatter.formatCellValue(row.getCell(1)).trim().toUpperCase();
                if (idStr.isEmpty() || excelStatus.isEmpty()) {
                    continue;
                }

                Long id = Long.parseLong(idStr);
                var optJob = repository.findById(id);
                if (optJob.isPresent()) {
                    Internship job = optJob.get();
                    if (!excelStatus.equalsIgnoreCase(job.getStatus())) {
                        job.setStatus(excelStatus);
                        repository.save(job);
                        updatedCount++;
                    }
                }
            }
            return "Synced internships.xlsx to H2: updated " + updatedCount + " internship status(es).";
        } catch (Exception e) {
            return "Failed to sync Excel: " + e.getMessage();
        }
    }

    @Tool(description = "Save a newly discovered internship into the local H2 database. Automatically skips duplicates based on URL and auto-syncs with internships.xlsx.")
    public String saveInternship(
            @ToolParam(description = "Job title, e.g. 'Software Engineer Intern'") String title,
            @ToolParam(description = "Company name, e.g. 'Carsome' or 'Grab'") String company,
            @ToolParam(description = "Job location, e.g. 'Kuala Lumpur' or 'Selangor'") String location,
            @ToolParam(description = "Direct URL to the job posting") String url) {

        syncFromExcel();

        if (url == null || url.isBlank()) {
            return "Skipped: URL is required to save an internship.";
        }

        String cleanUrl = url.split("\\?")[0].trim(); // Strip tracking params to prevent duplicate URLs
        if (repository.existsByUrl(cleanUrl)) {
            return "Duplicate skipped: '" + title + "' at " + company + " is already saved.";
        }

        String safeTitle = (title == null || title.isBlank()) ? "Unknown Role" : title.trim();
        String safeCompany = (company == null || company.isBlank()) ? "Unknown Company" : company.trim();
        String safeLocation = (location == null || location.isBlank()) ? "Malaysia" : location.trim();

        Internship saved = repository.save(new Internship(safeTitle, safeCompany, safeLocation, cleanUrl));
        writeExcelFile();
        return String.format("Saved [ID:%d] %s at %s (%s)", saved.getId(), safeTitle, safeCompany, safeLocation);
    }

    @Tool(description = "Retrieve saved internships from the database after automatically syncing manual status changes from internships.xlsx. Pass status 'NEW', 'APPLIED', 'INTERVIEW', 'SKIPPED', or 'ALL'.")
    public String getInternships(
            @ToolParam(description = "Filter by status: NEW, APPLIED, INTERVIEW, SKIPPED, or ALL") String status) {

        syncFromExcel();

        List<Internship> results;
        if (status == null || status.isBlank() || status.equalsIgnoreCase("ALL")) {
            results = repository.findAllByOrderByFoundDateDesc();
        } else {
            results = repository.findByStatusIgnoreCaseOrderByFoundDateDesc(status.trim());
        }

        if (results.isEmpty()) {
            return "No internships found with status: " + (status == null ? "ALL" : status);
        }

        return results.stream()
                .limit(25)
                .map(j -> String.format("[ID:%d] [%s] %s at %s (%s) -> %s",
                        j.getId(), j.getStatus(), j.getTitle(), j.getCompany(), j.getLocation(), j.getUrl()))
                .collect(Collectors.joining("\n"));
    }

    @Tool(description = "Fetch new software/tech internships from public Greenhouse and Lever company APIs in Malaysia and auto-sync with internships.xlsx.")
    public String fetchNewInternships(
            @ToolParam(description = "Role keyword to filter by, e.g. 'intern' or 'software'") String keyword) {

        syncFromExcel();

        List<String> newMatches = new ArrayList<>();
        String query = (keyword == null || keyword.isBlank()) ? "intern" : keyword.toLowerCase();

        // 1. Check Greenhouse APIs
        for (String board : GREENHOUSE_BOARDS) {
            try {
                String apiUrl = "https://boards-api.greenhouse.io/v1/boards/" + board + "/jobs";
                String json = Jsoup.connect(apiUrl).ignoreContentType(true).timeout(10000).execute().body();
                JsonNode jobs = mapper.readTree(json).path("jobs");

                for (JsonNode job : jobs) {
                    String title = job.path("title").asString();
                    String location = job.path("location").path("name").asString();
                    String url = job.path("absolute_url").asString().split("\\?")[0];

                    if (isMalaysiaRole(location, title, query) && !repository.existsByUrl(url)) {
                        Internship saved = repository.save(new Internship(title, board.toUpperCase(), location, url));
                        newMatches.add(String.format("[ID:%d] %s at %s (%s) -> %s",
                                saved.getId(), title, board.toUpperCase(), location, url));
                    }
                }
            } catch (Exception ignored) {
            }
        }

        // 2. Check Lever APIs
        for (String board : LEVER_BOARDS) {
            try {
                String apiUrl = "https://api.lever.co/v0/postings/" + board + "?mode=json";
                String json = Jsoup.connect(apiUrl).ignoreContentType(true).timeout(10000).execute().body();
                JsonNode jobs = mapper.readTree(json);

                for (JsonNode job : jobs) {
                    String title = job.path("text").asString();
                    String location = job.path("categories").path("location").asString();
                    String url = job.path("hostedUrl").asString().split("\\?")[0];

                    if (isMalaysiaRole(location, title, query) && !repository.existsByUrl(url)) {
                        Internship saved = repository.save(new Internship(title, board.toUpperCase(), location, url));
                        newMatches.add(String.format("[ID:%d] %s at %s (%s) -> %s",
                                saved.getId(), title, board.toUpperCase(), location, url));
                    }
                }
            } catch (Exception ignored) {
            }
        }

        if (newMatches.isEmpty()) {
            return "No new API internships found. Use your browser tool to check JobStreet, Hiredly, or Developer Kaki and call saveInternship.";
        }
        writeExcelFile();
        return String.join("\n", newMatches.stream().limit(10).toList());
    }

    @Tool(description = "Update the application status of a tracked internship (e.g. APPLIED, SKIPPED, INTERVIEW) and automatically export the updated table to internships.xlsx.")
    public String updateInternshipStatus(
            @ToolParam(description = "Database ID of the internship") Long id,
            @ToolParam(description = "New status: APPLIED, SKIPPED, or INTERVIEW") String status) {

        return repository.findById(id)
                .map(job -> {
                    job.setStatus(status.toUpperCase());
                    repository.save(job);
                    writeExcelFile();
                    return "Updated ID " + id + " (" + job.getTitle() + ") to " + status.toUpperCase();
                })
                .orElse("Internship ID " + id + " not found.");
    }

    private boolean isMalaysiaRole(String location, String title, String query) {
        String loc = location.toLowerCase();
        String t = title.toLowerCase();
        boolean isMalaysia = loc.contains("malaysia") || loc.contains("kuala lumpur") || loc.contains("selangor");
        boolean matchesRole = t.contains(query) || t.contains("intern");
        return isMalaysia && matchesRole;
    }
}
