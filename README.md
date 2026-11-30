# Internship Tracker MCP Server

An MCP (Model Context Protocol) server for **Hermes Agent** (or any MCP-compatible AI agent) that finds open internships, saves them to a local **H2 database**, and keeps an **Excel sheet** (`internships.xlsx`) in sync automatically.

Give your AI agent your resume. It picks role keywords that match your skills and calls this server's tools to fetch and save matching internships.

## Features

- **Scrapes job boards**: pulls postings from public Greenhouse and Lever company APIs (Malaysia-focused by default), filtered by keyword.
- **Agent-assisted discovery**: the agent can browse other sites (JobStreet, Hiredly, Developer Kaki, etc.) and save what it finds with `saveInternship`.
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

---

## Prerequisites

- **Java 21+** (`java -version`)
- **Git**
- Maven is **not** required globally—the project includes the Maven Wrapper (`mvnw` / `mvnw.cmd`).

---

## 1. Set Up & Build the Spring Boot MCP Server

### 1.1 Clone the repository

```bash
git clone https://github.com/S1ngL3t0nZz/internship-tracker-mcp.git
cd internship-tracker-mcp
```

### 1.2 Configure local file paths

The database, Excel output, and log file paths are currently hardcoded. Update them to match your machine before building:

1. **`demo/src/main/resources/application.properties`**
   - `spring.datasource.url` — where the H2 database file is stored (e.g., `jdbc:h2:file:/path/to/data/internships-db;AUTO_SERVER=TRUE;WRITE_DELAY=0`)
   - `logging.file.name` — where the MCP server writes logs (e.g., `/path/to/internship-mcp.log`)
2. **`demo/src/main/java/com/example/demo/InternshipToolsService.java`**
   - `EXCEL_PATH` — where `internships.xlsx` is exported and synced from
   - *(Optional)* `GREENHOUSE_BOARDS` and `LEVER_BOARDS` — add or change company board slugs you want to scrape

> **Note on Spring Boot stdio MCP settings:** `application.properties` already disables the web server (`spring.main.web-application-type=none`), startup banner (`spring.main.banner-mode=off`), and console logging (`logging.threshold.console=OFF`) so stdout stays clean for MCP JSON-RPC communication. All Spring logs go to `logging.file.name` instead.

### 1.3 Build the executable JAR

On **macOS / Linux / WSL2**:
```bash
cd demo
./mvnw clean package -DskipTests
```

On **Windows (PowerShell / CMD)**:
```powershell
cd demo
.\mvnw.cmd clean package -DskipTests
```

This builds the runnable JAR at:
```text
demo/target/demo-0.0.1-SNAPSHOT.jar
```

---

## 2. Install Hermes Agent

Install **Hermes Agent** (by Nous Research):

On **macOS / Linux / WSL2**:
```bash
curl -fsSL https://hermes-agent.nousresearch.com/install.sh | bash
```

On **Windows (PowerShell)**:
```powershell
iex (irm https://hermes-agent.nousresearch.com/install.ps1)
```

Then run the initial setup wizard to configure your LLM provider and API key:
```bash
hermes setup
```

---

## 3. Connect the MCP Server to Hermes

Open (or create) your Hermes configuration file at **`~/.hermes/config.yaml`** (on Windows: `%USERPROFILE%\.hermes\config.yaml`) and register the JAR under `mcp_servers`:

```yaml
mcp_servers:
  internship_tracker:
    command: "java"
    args:
      - "-jar"
      - "/absolute/path/to/internship-tracker-mcp/demo/target/demo-0.0.1-SNAPSHOT.jar"
```

> **Windows path example:** `"C:/Users/YourName/projects/internship-tracker-mcp/demo/target/demo-0.0.1-SNAPSHOT.jar"`

### Verify & manage tools

You can inspect or toggle which tools from the server Hermes is allowed to call:
```bash
hermes mcp configure internship_tracker
```

*(Using another MCP client like Claude Desktop or Cursor? Add it to your client's `mcpServers` JSON instead:)*
```json
{
  "mcpServers": {
    "internship-tracker": {
      "command": "java",
      "args": ["-jar", "/absolute/path/to/internship-tracker-mcp/demo/target/demo-0.0.1-SNAPSHOT.jar"]
    }
  }
}
```

---

## 4. Run & Use It

Start a Hermes chat session:
```bash
hermes chat
```

Paste your resume into the chat and ask Hermes to find and track internships for you, for example:

> "Here's my resume. Find software engineering internships that match my skills and save them to my tracker."

- Matching internships are saved to your local **H2 database** and automatically exported to **`internships.xlsx`**.
- If you update a row's **Status** dropdown in `internships.xlsx` (e.g., `NEW` → `APPLIED`), the server automatically syncs that change back into H2 the next time a tool runs (or when you call `syncFromExcel`).

## Privacy

Your H2 database (`demo/data/`), Excel sheet (`*.xlsx`), and log files (`*.log`) are git-ignored, so your personal tracking data stays on your machine.
