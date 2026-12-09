// Shared frontend settings.
// USE_MOCK_API = false: login and register call the real Spring Boot backend
// (start it with the dev profile first). Set it to true locally to work without a backend;
// don't commit it as true.
export const USE_MOCK_API = false;

// Relative path: in dev, Vite proxies /api to http://localhost:8080 (see vite.config.js).
export const API_BASE_URL = "/api/v1";
