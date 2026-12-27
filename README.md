# AdmitFlow

**A Multi-Institution Admission and Application Management System**

AdmitFlow is a web-based admissions management platform designed to streamline institutional admission operations, from student enquiries and applications to document verification, eligibility evaluation, merit generation, allotment and final admission.

The platform is being developed with an emphasis on secure access, institution-level data isolation, reliable data processing and maintainable application architecture.

**Development model:** Individual development — all assigned weekly tasks are handled by one developer.

---

## Project Objectives

- Digitize student enquiry and admission workflows.
- Provide secure staff authentication and institution-aware access.
- Manage courses, applications and admission records.
- Support document submission and verification.
- Implement eligibility, scholarship and merit evaluation rules.
- Generate deterministic merit lists and admission allotments.
- Support reliable historical data imports.
- Provide a tested, documented and deployable application.

---

## Technology Stack

| Layer | Technology |
|---|---|
| Frontend | React 18, TypeScript |
| Build tool | Vite |
| Styling | Tailwind CSS |
| Backend | Java 21, Spring Boot 3.5 |
| Database | PostgreSQL 17 |
| ORM | Spring Data JPA, Hibernate |
| Database migrations | Flyway |
| Authentication | Spring Security |
| API communication | REST APIs |
| Backend testing | JUnit 5, Spring Boot Test, MockMvc |
| Integration testing | Testcontainers |
| Containerization | Docker, Docker Compose |
| Version control | Git, GitHub |

---

## Project Structure

AdmitFlow/
├── backend/
│   └── src/
│       ├── main/
│       │   ├── java/com/admitflow/
│       │   │   ├── auth/
│       │   │   ├── institution/
│       │   │   ├── course/
│       │   │   ├── enquiry/
│       │   │   ├── application/
│       │   │   ├── document/
│       │   │   ├── admission/
│       │   │   ├── eligibility/
│       │   │   ├── scholarship/
│       │   │   ├── allotment/
│       │   │   └── import/
│       │   └── resources/db/migration/
│       └── test/java/com/admitflow/
├── frontend/
├── docker-compose.yml
├── .github/workflows/ci.yml
└── README.md
```

---

# Development Roadmap

The project is organized into four development weeks, with four assigned tasks per week. All sixteen tasks are the responsibility of the individual developer.

## Week 1 — Understand Brief and Set Up

**Objective:** Understand the project requirements and establish the technical foundation.

### Assigned tasks

1. **Requirement and BRD analysis**
   - Study the business requirements document.
   - Understand the admission process and expected workflows.
   - Identify functional and non-functional requirements.
   - Record unresolved requirements and client decisions.

2. **Repository and development environment setup**
   - Set up the project repository.
   - Configure the development environment.
   - Establish the backend and frontend project structure.
   - Configure the required development tools.

3. **System architecture and database design**
   - Define the application architecture.
   - Identify major modules and their responsibilities.
   - Design the initial database entities and relationships.
   - Consider institution-level data separation.

4. **API contract and implementation planning**
   - Identify required API endpoints.
   - Define request and response structures.
   - Map the initial application workflows.
   - Establish the implementation sequence and development plan.

**Expected outcome:** An understood project scope, initialized repository, development environment, architecture and initial database/API design.

## Week 2 — Core Applications and Multi-Tenancy

**Objective:** Implement the first working admissions and application workflows with institution-aware access.

### Assigned tasks

1. **Core authentication and institution-aware access**
   - Implement staff authentication.
   - Support institution-specific access.
   - Protect authenticated application endpoints.
   - Enforce institution-level data isolation.

2. **Course and enquiry workflows**
   - Implement course retrieval.
   - Integrate course selection into enquiry creation.
   - Implement student enquiry creation and tracking.
   - Support the enquiry-to-admission workflow.

3. **Application and document workflows**
   - Implement online application submission.
   - Provide application status lookup.
   - Implement document submission and upload workflows.
   - Support secure document review operations.

4. **Duplicate prevention, integration and change requests**
   - Prevent duplicate application submissions according to approved rules.
   - Integrate frontend and backend workflows.
   - Add integration and workflow tests.
   - Implement the approved Week 2 change request.

**Expected outcome:** A functional first working slice supporting staff login, courses, enquiries, admissions, applications and document workflows.

## Week 3 — Rules, Allotment and Data Load

**Objective:** Implement the admission business rules, deterministic allocation and reliable data-import workflows.

### Assigned tasks

1. **Eligibility, scholarship and admission rules**
   - Implement eligibility rules.
   - Implement scholarship calculations.
   - Implement merit calculation.
   - Implement tie-break rules.
   - Implement category-seat rules.
   - Implement refund rules.
   - Add unit tests for the implemented business rules.

2. **Deterministic allotment and staff approval**
   - Implement deterministic merit-list generation.
   - Develop the admission allotment workflow.
   - Ensure repeatable results for identical inputs.
   - Implement staff review and approval functionality.

3. **Background data import**
   - Implement background import processing.
   - Support idempotent import operations.
   - Prevent duplicate processing of the same input.
   - Provide row-by-row import results and error reporting.

4. **Concurrency, privacy and acceptance findings**
   - Add Testcontainers-based integration tests.
   - Test concurrent application and admission operations.
   - Check application logs for personal-data exposure.
   - Address identified acceptance-test findings.

**Expected outcome:** Tested admission business rules, deterministic allotment, staff approval, reliable import processing and improved application security.

## Week 4 — Release and Client Walkthrough

**Objective:** Complete final validation, address acceptance feedback, prepare documentation and demonstrate the working application.

### Assigned tasks

1. **User acceptance testing and issue resolution**
   - Execute the agreed UAT scenarios.
   - Identify and resolve reported defects.
   - Verify the corrected workflows.
   - Record outstanding issues and their status.

2. **Security, institution isolation and backup verification**
   - Perform final institution-isolation checks.
   - Review authentication and authorization.
   - Verify application security and data-handling controls.
   - Verify database backup and recovery procedures.

3. **Documentation and release preparation**
   - Prepare the staff user guide.
   - Prepare release notes.
   - Document application setup and operational requirements.
   - Organize final testing and deployment evidence.

4. **Demonstration, release and handover**
   - Prepare the project demonstration video.
   - Prepare the final presentation.
   - Demonstrate the application and agreed live changes.
   - Complete release preparation and project handover.

**Expected outcome:** A validated, documented and demonstrable application with release evidence and handover materials.

---

# Implementation Status

## Completed work — Weeks 1 and 2

The following capabilities have been implemented and verified in the current development branch.

### 1. Authentication and access control

- Staff login and logout.
- Institution-aware authentication.
- Session-based access control.
- CSRF-protected operations.
- Protection of authenticated API endpoints.
- Institution-level access restrictions.

### 2. Dashboard

- Course overview.
- Enquiry statistics.
- Recent enquiry information.
- Active course information.
- Navigation between application sections.

### 3. Course and enquiry management

- Institution-scoped course retrieval.
- Course selection during enquiry creation.
- Student enquiry creation.
- Student and parent contact information.
- Enquiry source and notes.
- Enquiry listing and status tracking.

### 4. Admission workflow

- Enquiry-to-admission conversion.
- Admission number and academic session capture.
- Admission register.
- Admission record retrieval and display.

### 5. Application and document management

- Online application submission.
- Application status lookup.
- Application and document database schema.
- Secure document storage workflow.
- Document review functionality.
- Token-protected document upload workflow.
- Duplicate application prevention.

### 6. Testing and verification

- Backend integration and unit tests.
- Institution-isolation tests.
- Application submission tests.
- Application status tests.
- Document upload and review tests.
- Frontend production build.
- Manual end-to-end workflow verification.

### Verification evidence

| Verification | Recorded result |
|---|---|
| Backend test suite | 73 tests passed |
| Backend build | BUILD SUCCESS |
| Frontend production build | Successful |
| Manual functional checks | 7 of 7 passed |
| Institution-isolation assertions | Passed in backend test suite |

The recorded verification results apply to the implementation tested at the end of Week 2.

---

# Pending Work — Weeks 3 and 4

The following eight tasks remain to be completed.

| Week | Task | Status |
|---|---|---|
| 3 | Eligibility, scholarship, merit, tie-break, category-seat and refund rules | Pending |
| 3 | Deterministic allotment and staff approval | Pending |
| 3 | Idempotent background import with row-by-row reporting | Pending |
| 3 | Testcontainers concurrency tests, personal-data log checks and acceptance fixes | Pending |
| 4 | UAT and issue resolution | Pending |
| 4 | Security, isolation and backup verification | Pending |
| 4 | Staff guide and release documentation | Pending |
| 4 | Demo video, presentation, live-change demonstration, release and handover | Pending |

---

# Local Development Setup

## Prerequisites

- Java Development Kit 21
- Node.js and npm
- Docker Desktop
- Git

## 1. Environment configuration

Create a local `.env` file in the repository root.

Example:

```env
POSTGRES_DB=admitflow
POSTGRES_USER=admitflow_user
POSTGRES_PASSWORD=your_local_password

SPRING_PROFILES_ACTIVE=dev
ADMITFLOW_BOOTSTRAPADMIN_ENABLED=true

DEV_ADMIN_INSTITUTION_CODE=DEV001
DEV_ADMIN_INSTITUTION_NAME=Development Institution
DEV_ADMIN_FULL_NAME=Development Administrator
DEV_ADMIN_EMAIL=admin@example.test
DEV_ADMIN_PASSWORD=your_local_admin_password
```

Use secure local credentials. Never commit the `.env` file or publish passwords and tokens.

## 2. Start PostgreSQL

From the repository root:

```powershell
docker compose up -d postgres
docker compose ps
```

The default Docker Compose configuration maps PostgreSQL to host port `5432`. If a different local port is required, configure the backend datasource URL to match.

## 3. Run the backend

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Backend:

`http://localhost:8080`

Health endpoint:

`http://localhost:8080/actuator/health`

## 4. Run the frontend

Open another terminal:

```powershell
cd frontend
npm install
npm run dev
```

Frontend:

`http://localhost:5173`

---

# Testing Commands

## Backend test suite

```powershell
cd backend
.\mvnw.cmd clean test
```

## Frontend production build

```powershell
cd frontend
npm run build
```

## Frontend lint

```powershell
cd frontend
npm run lint
```

---

# Security and Data Protection

- Keep credentials and secrets in environment variables.
- Never commit `.env` files.
- Enforce institution-level authorization in backend services and data access.
- Protect authenticated endpoints.
- Validate uploaded files and restrict document access.
- Avoid logging passwords, tokens and personal applicant information.
- Do not commit real student or applicant records.
- Verify database backup and recovery before production release.

---

# Development and Version Control

The project uses Git and GitHub for source-code management.

Development work is organized into task-specific branches.

Recommended workflow:

1. Start from the appropriate development branch.
2. Create or switch to the assigned task branch.
3. Implement the assigned task.
4. Add or update relevant tests.
5. Run backend tests and frontend builds.
6. Review the changes.
7. Commit with a descriptive message.
8. Push the task branch to GitHub.
9. Verify the pushed changes.

---

# Project Completion Criteria

The project will be considered ready for final handover when:

- All assigned Week 1–4 tasks are completed.
- Admission business rules are implemented and tested.
- Allotment results are deterministic and support staff approval.
- Historical data import is reliable and idempotent.
- Concurrency and security checks are completed.
- UAT findings are addressed or documented.
- Institution isolation and backup procedures are verified.
- Staff and release documentation is complete.
- Demonstration and handover materials are ready.

---

## Project Ownership

All assigned development tasks, implementation activities, testing, documentation and release preparation are undertaken by one developer.

**Project:** AdmitFlow  
**Development approach:** Individual end-to-end ownership  
**Planned duration:** Four development weeks  
**Repository:** GitHub

