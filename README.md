# Internship Tracker MCP Server

An MCP (Model Context Protocol) server for **Hermes** (or any MCP-compatible AI agent) that finds open internships, saves them to a local **H2 database**, and keeps an **Excel sheet** (`internships.xlsx`) in sync automatically.

Give your AI agent your resume. It picks role keywords that match your skills and calls this server's tools to fetch and save matching internships.

## Features

- **Scrapes job boards**: pulls postings from public Greenhouse and Lever company APIs (Malaysia-focused by default), filtered by keyword.
- **Agent-assisted discovery**: the agent can browse other sites (JobStreet, Hiredly, Developer Kaki, ...) and save what it finds with `saveInternship`.
- **Local H2 database**: every internship is stored on disk. Duplicates are skipped by URL, with tracking parameters removed first.
- **Excel sync in both directions**: each change is exported to `internships.xlsx`, which has a Status dropdown (`NEW`, `APPLIED`, `INTERVIEW`, `SKIPPED`). Status edits you make in Excel are read back into the database.

## MCP Tools

| Tool | Description |
|------|-------------|
| `fetchNewInternships(keyword)` | Fetch new internships from Greenhouse/Lever boards and save them |
| `saveInternship(title, company, location, url)` | Save an internship the agent found manually |
| `getInternships(status)` | List saved internships (`NEW`, `APPLIED`, `INTERVIEW`, `SKIPPED`, `ALL`) |
| `updateInternshipStatus(id, status)` | Change an internship's status |
| `exportToExcel()` | Regenerate `internships.xlsx` |
| `syncFromExcel()` | Read status changes from Excel into the database |

## Tech Stack

Java 21 · Spring Boot 4 · Spring AI MCP Server (stdio) · Spring Data JPA · H2 · Apache POI · Jsoup

## Getting Started

### 1. Build

```bash
cd demo
./mvnw clean package -DskipTests
```

### 2. Configure paths

The database, Excel, and log paths are currently hardcoded. Change them to match your machine:

- `demo/src/main/resources/application.properties`: `spring.datasource.url`, `logging.file.name`
- `demo/src/main/java/com/example/demo/InternshipToolsService.java`: `EXCEL_PATH`

To scrape other companies, edit `GREENHOUSE_BOARDS` / `LEVER_BOARDS` in `InternshipToolsService.java`.

### 3. Register with Hermes (or another MCP client)

Add a stdio MCP server entry that runs the jar, for example:

```json
{
  "mcpServers": {
    "internship-tracker": {
      "command": "java",
      "args": ["-jar", "/path/to/internship-tracker/demo/target/demo-0.0.1-SNAPSHOT.jar"]
    }
  }
}
```

### 4. Use it

Paste your resume into the chat and ask, for example:

> "Here's my resume. Find software internships that fit my skills and save them to my tracker."

## Privacy

Your database (`demo/data/`), Excel sheet, and log files are git-ignored, so they stay on your machine.
