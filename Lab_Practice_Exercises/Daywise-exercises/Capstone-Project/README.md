# Student Management Capstone

## Overview

This capstone combines a React/Vite frontend with a Spring Boot/MySQL backend for a Student Management interface.

## Structure

```text
Capstone-Project/
├── README.md
├── screenshots/
└── src/
    ├── backend/
    └── frontend/
```

## Backend

```powershell
cd src\backend
mvn spring-boot:run
```

The backend uses `student_db` at `localhost:3306` and reads `DB_USERNAME` and `DB_PASSWORD`. It runs on port 8080.

## Frontend

```powershell
cd src\frontend
npm install
npm run dev
```

The frontend is React 19 with React Router and Vite 6. The Vite configuration provides a `/api` proxy to `http://localhost:8080`.

## Build

```powershell
cd src\frontend
npm run build

cd ..\backend
mvn clean package
```

The frontend includes student management screens and routing. Login behavior is demonstration-only and does not implement production authentication.
