# HireLens AI

HireLens AI is a Spring Boot and React application for reviewing resumes. A signed-in user can upload a text-based PDF, get structured feedback from Google Gemini, compare skills with an optional job description, and revisit or delete saved analyses.

## Requirements

- Java 21 or newer
- PostgreSQL
- Node.js and npm (needed to build and test the frontend)
- A Gemini API key for resume analysis

## Run locally

1. Create the database:

   ```sql
   CREATE DATABASE hirelens;
   ```

2. From the project root, configure the required credentials and start the backend in PowerShell:

   ```powershell
   $env:DB_PASSWORD = "your-postgresql-password"
   $env:GEMINI_API_KEY = "your-gemini-api-key"
   .\mvnw.cmd spring-boot:run
   ```

   The defaults are `jdbc:postgresql://localhost:5432/hirelens`, database username `postgres`, and Gemini model `gemini-3.5-flash-lite`. Override them with `DB_URL`, `DB_USERNAME`, and `GEMINI_MODEL` if needed. Set `JWT_SECRET` to a secure secret of at least 32 characters outside local development; the configured default is for development only. `JWT_EXPIRATION_MS` controls token lifetime and defaults to 24 hours.

3. Build the React frontend and start the backend:

   ```powershell
   cd frontend-src
   npm install
   npm run build
   cd ..
   .\mvnw.cmd spring-boot:run
   ```

   The frontend build is written to Spring Boot's static resources. Open `http://localhost:8080/` to sign in or create an account, then use the resume workspace. For frontend development with Vite's hot reload, run:

   ```powershell
   cd frontend-src
   npm run dev
   ```

   Vite serves the frontend at `http://localhost:5173` and proxies API and OAuth requests to the backend at port 8080.

## Deploy on Render

The repository includes a `render.yaml` Blueprint and a `Dockerfile` that build the React frontend and package it with the Spring Boot app. Create a free PostgreSQL database with a provider such as Neon, then in Render choose **New → Blueprint**, connect this repository, and provide the database URL, username, password, and Gemini API key when prompted. Use a JDBC URL in the form `jdbc:postgresql://HOST:5432/DATABASE?sslmode=require`; use the values supplied by your database provider. The Blueprint generates a `JWT_SECRET`. Set `APP_BASE_URL` to the deployed Render service URL after it is created. Configure the Google OAuth redirect URI as `https://YOUR-SERVICE.onrender.com/login/oauth2/code/google` if enabling Google sign-in.

Render's free web service can spin down while idle, so the first request after inactivity may take longer. Free database availability and retention depend on the PostgreSQL provider. Existing MySQL data is not copied automatically; migrate/export it separately if it needs to be retained.

## Authentication and configuration

The application supports email/password registration and login using JWT bearer tokens. Google sign-in is optional; configure both `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` to enable it. Configure the Google OAuth redirect URI as `http://localhost:8080/login/oauth2/code/google` for local development (adjust the host for deployment).

Password reset uses email. Configure `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_SMTP_AUTH`, `MAIL_STARTTLS`, and `MAIL_FROM` (which defaults to `MAIL_USERNAME`), and set `APP_BASE_URL` to the URL users should open from the reset email. A mail sender and sender address must be configured; requests for existing accounts return HTTP 503 with a setup or delivery error if email cannot be sent. Requests for unknown email addresses keep a generic response. Reset links expire after 30 minutes.

## API

The `/api/auth` endpoints for registration, login, current-user lookup, forgot-password, and reset-password are public. Other `/api/**` endpoints require `Authorization: Bearer <token>`. CSRF protection is disabled because the API is stateless and authenticated with bearer tokens.

- `POST /api/auth/register` and `POST /api/auth/login` accept JSON and return a JWT.
- `GET /api/auth/me` returns the signed-in user.
- `POST /api/auth/forgot-password` and `POST /api/auth/reset-password` handle password recovery.
- `POST /api/resumes/analyze` accepts `multipart/form-data` with a `resume` PDF and optional `jobDescription`.
- `GET /api/resumes/history?page=0&size=20` returns the signed-in user's saved analyses. Page size is limited to 50.
- `DELETE /api/resumes/history/{id}` deletes an analysis belonging to the signed-in user.

## Tests

Run the backend test suite from the project root and the frontend tests from `frontend-src`:

```powershell
.\mvnw.cmd test
cd frontend-src
npm test
```

## Current limitations and privacy

- Only text-based PDFs are supported; scanned/image-only PDFs and DOCX files are not. PDFs are limited to 3 MB, 100 pages, and 40,000 extracted text characters. Job descriptions are limited to 20,000 characters.
- Resume text and an optional job description are sent to Google Gemini for analysis. Do not upload documents unless you are comfortable with that processing.
- Original resume files are not retained, but the analysis result, original filename, and optional job description are saved in the database for signed-in users until deleted.
- Email verification and job suggestions are not implemented.
