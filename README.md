# xmas-auction

Spring Boot 3 (Java 17) REST API + React (Vite) frontend, with full CRUD for an `Item` already wired end to end.

## Run the tests

```bash
cd backend && ./mvnw test     # backend (JUnit + MockMvc)
cd frontend && npm test       # frontend (Vitest + React Testing Library); npm run test:watch to re-run on save
```

## Create a new project from this template

```bash
./create-project.sh <project-name> [base-package] [parent-dir]

# examples
./create-project.sh todo-app                       # -> ../todo-app, package com.example.app
./create-project.sh todo-app com.jess.todo         # also renames the Java package
./create-project.sh todo-app com.jess.todo ~/code  # -> ~/code/todo-app
```

The script copies everything except build output (`node_modules`, `target`, `dist`), replaces the template name, and moves the Java sources to your package. It also runs `git init` on `main` and makes the first commit, so the new project starts as its own repo (add a remote with `git remote add origin <url>`).

## Run it

Two terminals:

```bash
cd backend && ./mvnw spring-boot:run        # API on http://localhost:8080
cd frontend && npm install && npm run dev   # UI on http://localhost:5173
```

Open http://localhost:5173. Vite proxies `/api/*` to the backend, so there's no CORS config.

If port 8080 is taken:

```bash
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=8081
cd frontend && BACKEND_URL=http://localhost:8081 npm run dev
```

## Live reload

- **Frontend:** saving anything in `frontend/src` updates the browser immediately (Vite hot reload).
- **Backend:** Spring Boot DevTools restarts the app in a second or two whenever compiled classes change. Saving a `.java` file doesn't compile it, so trigger a build:
  - IntelliJ: Cmd+F9 (Build Project). For fully automatic reloads, enable *Settings → Build, Execution, Deployment → Compiler → Build project automatically* and *Settings → Advanced Settings → Allow auto-make to start even if developed application is currently running*.
  - Terminal: run `./mvnw compile` in a second terminal.

Every backend restart resets the in-memory database to the rows in `data.sql`.

## API

| Method | Path              | Body                        | Response         |
|--------|-------------------|-----------------------------|------------------|
| GET    | `/api/items`      |                             | 200, list        |
| GET    | `/api/items/{id}` |                             | 200, or 404      |
| POST   | `/api/items`      | `{"name","description"}`    | 201, created     |
| PUT    | `/api/items/{id}` | `{"name","description"}`    | 200, or 404      |
| DELETE | `/api/items/{id}` |                             | 204, or 404      |

`name` is required (max 100 characters). Invalid input returns 400.

## Layout

```
backend/
  pom.xml
  src/main/java/com/example/app/
    Application.java          Spring Boot entry point
    item/Item.java            JPA entity + validation
    item/ItemRepository.java  Spring Data repository
    item/ItemController.java  REST CRUD endpoints
  src/main/resources/
    application.properties    H2 in-memory DB, H2 console at /h2-console
    data.sql                  seed rows
  src/test/.../ItemControllerTest.java
frontend/
  vite.config.js              /api proxy
  src/api.js                  fetch wrappers for each endpoint
  src/App.jsx                 list / add / edit / delete UI
  src/App.test.jsx            Vitest + React Testing Library tests (fetch is stubbed)
  src/setupTests.js           jest-dom matchers, cleanup between tests
```

## Adding another resource

Copy the `item` package (entity, repository, controller), rename it, then add matching functions to `src/api.js` and a component that uses them. The H2 database rebuilds tables from your entities on every start, and data resets each restart.
