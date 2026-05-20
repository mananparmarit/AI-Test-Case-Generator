# AI-Driven Change-Aware Automated JUnit Test Generator

**M.Tech Dissertation Project — BITS Pilani WILP**

An intelligent tool that automatically generates JUnit 5 tests for Java code — but **only for methods that actually changed** — using AST-based impact analysis and AI.

---

## What Does This Tool Do?

1. You change some Java code and commit
2. The tool **detects exactly which methods changed** (using AST comparison, not text diff)
3. It **finds all affected classes** through a dependency graph (BFS traversal)
4. It **generates JUnit 5 tests** using AI (GPT-4 or offline template)
5. Test files are written to `src/test/java/` automatically

**Total time: ~3 seconds. Zero manual effort.**

---

## Architecture

```
Developer changes code → Git Commit / CLI trigger
                              │
                              ▼
              ┌──────────────────────────────┐
              │  Phase 1: CHANGE DETECTION   │
              │  JGit + JavaParser AST diff  │
              └──────────────┬───────────────┘
                              │
                              ▼
              ┌──────────────────────────────┐
              │  Phase 2: IMPACT ANALYSIS    │
              │  Dependency Graph + BFS      │
              └──────────────┬───────────────┘
                              │
                              ▼
              ┌──────────────────────────────┐
              │  Phase 3: AI TEST GENERATION │
              │  Flask API → GPT-4/Template  │
              └──────────────┬───────────────┘
                              │
                              ▼
              ┌──────────────────────────────┐
              │  Phase 4: FILE WRITER        │
              │  Write to src/test/java/     │
              └──────────────────────────────┘
```

---

## Technology Stack

| Component | Technology | Purpose |
|-----------|-----------|---------|
| Core Engine | Java 17 | CLI tool, all analysis phases |
| AST Parsing | JavaParser 3.25 | Parse Java into AST, compare methods |
| Git Integration | JGit 6.x | Detect changed files from Git |
| JSON | Gson 2.10 | Communication with AI service |
| Config | SnakeYAML 2.2 | Read testgen-config.yml |
| Build | Maven + Shade Plugin | Package as single fat JAR |
| AI Service | Python 3.12 + Flask | REST API for test generation |
| AI Backend | OpenAI GPT-4 | High-quality test generation |
| Fallback | Smart Template Engine | Offline test generation (no API key) |
| Output | JUnit 5 | Generated test framework |

---

## Setup on a New Laptop (Step-by-Step)

### Prerequisites

| Software | Version | Download |
|----------|---------|----------|
| Java JDK | 17+ | https://docs.aws.amazon.com/corretto/latest/corretto-17-ug/downloads-list.html |
| Maven | 3.9+ | https://maven.apache.org/download.cgi |
| Python | 3.10+ | https://www.python.org/downloads/ |
| Git | Any | https://git-scm.com/downloads |

---

### Step 1: Install Java 17

Download and install **Amazon Corretto 17** (or Oracle JDK 17).

After installation, verify:
```cmd
java -version
```
Expected: `openjdk version "17.x.x"`

---

### Step 2: Install Maven

1. Download **Binary zip** from https://maven.apache.org/download.cgi
2. Extract to `C:\tools\apache-maven-3.9.x`
3. Add `C:\tools\apache-maven-3.9.x\bin` to your system **PATH**

Verify:
```cmd
mvn --version
```

---

### Step 3: Install Python 3.12

```cmd
winget install Python.Python.3.12
```

Or download from https://www.python.org/downloads/

**Important:** Check "Add Python to PATH" during installation.

Verify:
```cmd
python --version
```

---

### Step 4: Clone This Repository

```cmd
git clone https://github.com/mananparmarit/AI-Test-Case-Generator.git
cd AI-Test-Case-Generator
```

---

### Step 5: Build the Java Tool

```cmd
mvn clean package -DskipTests
```

This creates `target/ai-test-generator.jar` (the fat JAR with all dependencies bundled).

---

### Step 6: Install Python Dependencies

```cmd
pip install flask openai
```

---

### Step 7: (Optional) Configure OpenAI API Key

If you have an OpenAI API key for GPT-4 generation:

```cmd
copy ai-service\.env.example ai-service\.env
```

Edit `ai-service/.env` and add your key:
```
OPENAI_API_KEY=sk-your-key-here
```

**Without an API key, the smart template engine works as a free offline fallback.**

---

## How to Run

### Option A: Quick Run (All-in-one script)

```cmd
run-demo.bat
```

This script:
1. Starts the Python AI service
2. Runs the Java tool on the demo project
3. Shows detected changes and generated tests
4. Cleans up

---

### Option B: Manual Run (Step-by-step)

**Terminal 1 — Start AI Service:**
```cmd
python ai-service/app.py
```
(Keep this running. It listens on http://localhost:5000)

**Terminal 2 — Run the tool:**
```cmd
java -jar target/ai-test-generator.jar --project demo-project --no-stage
```

---

### Option C: Demo Workflow (Showcase change-awareness)

This demonstrates the "change-aware" feature:

```cmd
:: Step 1: Initialize demo project with Git (one-time setup)
setup-demo.bat

:: Step 2: Uncomment methods in demo-project service files:
::   - demo-project/src/main/java/com/example/service/OrderService.java
::   - demo-project/src/main/java/com/example/service/DiscountService.java
::   - demo-project/src/main/java/com/example/service/PaymentService.java

:: Step 3: Run the tool — it detects the newly uncommented methods
run-demo.bat
```

---

## Expected Output

```
=== AI Test Generator v1.0.0 ===

[Phase 1] Detecting changes...
  Found 3 changed Java file(s)

[Phase 2] Analyzing AST changes...
  Found 6 method change(s):
    -> ADDED: OrderService.calculateTotalWithDiscount(List, double)
    -> ADDED: DiscountService.getBulkDiscount(int)
    -> ADDED: PaymentService.generateReceiptId(Order)

[Phase 3] Analyzing impact...
  Dependency graph: 9 classes indexed
  DiscountService.getBulkDiscount impacts 2 class(es)

[Phase 4] Generating tests with AI...
  Generated 3 test class(es) from 6 method(s)

[Phase 5] Writing test files...
  Written: OrderServiceAITest.java
  Written: DiscountServiceAITest.java
  Written: PaymentServiceAITest.java

=== SUMMARY ===
  Changed methods: 6  |  Impacted classes: 7  |  Tests: 3 files
  Completed in 3.1 seconds
```

---

## Project Structure

```
AI-Test-Case-Generator/
├── src/main/java/com/testgen/       ← Java source code
│   ├── cli/CLI.java                 ← Main entry point
│   ├── analyzer/ChangeDetector.java ← AST comparison
│   ├── analyzer/ImpactAnalyzer.java ← BFS dependency analysis
│   ├── generator/AITestGenerator.java ← Prompt builder + AI caller
│   ├── git/GitIntegration.java      ← JGit change detection
│   ├── writer/TestFileWriter.java   ← Writes test files to disk
│   ├── config/AppConfig.java        ← YAML config loader
│   └── model/                       ← Data models
├── src/test/java/com/testgen/       ← 22 unit tests for the tool itself
├── ai-service/                      ← Python AI microservice
│   ├── app.py                       ← Flask REST API
│   ├── requirements.txt             ← Python dependencies
│   └── .env.example                 ← API key template
├── demo-project/                    ← Sample Java project for demos
│   └── src/main/java/com/example/
│       ├── service/OrderService.java
│       ├── service/DiscountService.java
│       ├── service/PaymentService.java
│       └── model/Product.java, Order.java
├── hooks/                           ← Git pre-commit hook scripts
├── pom.xml                          ← Maven build configuration
├── testgen-config.yml               ← Tool configuration
├── run-demo.bat                     ← Windows demo script
├── run-demo.sh                      ← Linux/Mac demo script
├── setup-demo.bat                   ← Demo Git setup script
└── README.md                        ← This file
```

---

## Configuration (testgen-config.yml)

```yaml
sourceDirectory: src/main/java
testDirectory: src/test/java

aiService:
  url: http://localhost:5000
  model: gpt-4
  timeoutSeconds: 30

analysis:
  maxDepth: 3

test:
  framework: junit5
  namingPattern: "{ClassName}AITest"
  maxTestsPerMethod: 5
  includeEdgeCases: true
  includeNullChecks: true
  includeBoundaryTests: true
  overwriteExisting: true
```

---

## Running Unit Tests (for the tool itself)

```cmd
mvn test
```

Expected: 22 tests, all passing.

---

## How It Works (Technical Summary)

1. **Change Detection**: JGit compares working directory vs HEAD commit. JavaParser builds AST for old and new versions. Methods are compared by normalized body — ignoring comments, whitespace, formatting.

2. **Impact Analysis**: All Java files are scanned to build a reverse dependency graph (who uses whom). BFS from each changed class finds all dependent classes organized by depth level.

3. **AI Generation**: A structured prompt is built containing: method code, change type (ADDED/MODIFIED), impacted class list. This is sent via HTTP POST to the Python Flask service which calls GPT-4 or uses the template fallback.

4. **Output**: Generated JUnit 5 test files are written to the standard Maven test directory with proper package declarations and imports.

---

## Troubleshooting

| Problem | Solution |
|---------|----------|
| `mvn` not found | Add Maven's `bin` folder to PATH |
| `java` not found | Install JDK 17 and add to PATH |
| AI service connection refused | Make sure `python ai-service/app.py` is running |
| Permission denied on JAR | Close any open Java processes |
| Tests show "Skipped (exists)" | Set `overwriteExisting: true` in config |

---

## Author

**Manan Pravinkumar Parmar**
- M.Tech Software Engineering, BITS Pilani WILP
- ID: 2024TM93030
- Organization: Thomson Reuters, Ahmedabad
- Supervisor: Pratik Mehta
