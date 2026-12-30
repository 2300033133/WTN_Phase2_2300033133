# Day 25: Angular CLI

## Purpose

Provides Angular source-template files for a student application.

## Implementation

- `src/main.ts`
- `src/app/app.ts`
- `src/app/student.service.ts`
- `proxy.conf.json` for `/api` to `http://localhost:8080`

This folder is a source template and does not contain a complete standalone Angular workspace or `angular.json`.

## Setup

Create a new Angular project in a separate folder:

```powershell
npm install -g @angular/cli
ng new student-angular-app --routing
```

Copy `src/main.ts` and the files under `src/app/` into the new project's corresponding `src/` paths. Copy `proxy.conf.json` to the Angular project root.

Start the Spring Boot backend on port 8080, then start Angular:

```powershell
ng serve --proxy-config proxy.conf.json
```
