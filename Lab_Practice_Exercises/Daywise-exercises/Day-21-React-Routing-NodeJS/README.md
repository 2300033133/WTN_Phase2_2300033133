# Day 21: React Routing and Node.js

## Purpose

Combines a React Router interface with a Node.js HTTP server and backend proxy configuration.

## Implementation

- React routes and protected student pages
- Student CRUD fetch requests to `/api/students`
- Vite proxy to `http://localhost:8080`
- `server.js` Node.js server on port 3000

## Run

Start the Node.js server:

```powershell
node server.js
```

Start the React app in another terminal:

```powershell
npm install
npm run dev
```

The Node server is available at `http://localhost:3000/students`.
