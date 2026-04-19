# Automatisch — Low-Level Architecture Deep Dive

## 1. System Topology

Automatisch runs as **four processes** orchestrated via Docker Compose:

```mermaid
graph LR
    Browser["React SPA<br/>(Vite / port 3000)"]
    Main["Main Process<br/>(Express API)"]
    Worker["Worker Process<br/>(BullMQ consumers)"]
    PG["PostgreSQL 14"]
    Redis["Redis 7"]

    Browser -->|REST API calls| Main
    Main -->|Knex/Objection ORM| PG
    Main -->|Enqueues jobs| Redis
    Worker -->|Dequeues & runs jobs| Redis
    Worker -->|Reads/writes data| PG
    Browser -->|Serves static in prod| Main
```

- **Main** (`src/server.js`) — Express HTTP server. Handles API requests, webhook ingestion, and serves the built frontend in production.
- **Worker** (`src/worker.js`) — Headless Node.js process. Consumes BullMQ jobs from Redis and executes flow automations.
- **PostgreSQL** — All persistent state (users, flows, steps, connections, executions).
- **Redis** — Job queue backing store for BullMQ. No application caching role.

Both Main and Worker share the same codebase; the `WORKER=true` env var in `docker-compose.yml` switches the entrypoint.

---

## 2. Backend: Express Application Layer

### 2.1 Entry Point & Middleware Stack

[app.js](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/app.js) assembles the Express app in this order:

1. **Sentry** — Error tracking init, request handler, tracing handler
2. **Bull Board** — Admin UI for inspecting BullMQ queues (mounted behind basic auth)
3. **Static assets handler** — Serves app icons from `src/apps/*/assets/`
4. **Morgan** — HTTP request logging
5. **Body parsers** — JSON and URL-encoded with configurable size limit; raw body preserved on `req.rawBody` for webhook signature verification
6. **CORS** — Configurable allowed origins
7. **Passport** — JWT authentication strategy configured via `configurePassport(app)`
8. **Router** — All API routes mounted at `/`
9. **Web UI handler** — In production, serves the pre-built React SPA as a catch-all
10. **404 handler** → **Sentry error handler** → **Custom error handler**

### 2.2 Route Architecture

[routes/index.js](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/routes/index.js) splits into five route groups:

| Mount Point | Purpose |
|---|---|
| `/webhooks` | Incoming webhook receiver for flow triggers (async + sync) |
| `/paddle` | Paddle payment webhook handler (EE) |
| `/healthcheck` | Liveness probe endpoint |
| `/api` | Public REST API (v1) consumed by the React frontend |
| `/api/v1/mcp` | MCP (Model Context Protocol) server endpoints (EE, guarded by `checkIsEnterprise`) |
| `/internal/api` | Internal API (admin/system operations, not exposed publicly) |

### 2.3 Webhook Ingestion

[routes/webhooks.js](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/routes/webhooks.js) accepts `GET/POST/PUT/PATCH` on two patterns:

- `/webhooks/flows/:flowId` — **Async** webhook. Enqueues the flow for background execution via the Worker, returns `200` immediately.
- `/webhooks/flows/:flowId/sync` — **Sync** webhook. Executes the flow inline in the Main process and returns the result (used for "respond with" actions).

Both go through middleware:
1. `checkIsQuotaExceeded` — Cloud billing enforcement
2. `verifyWebhookRequest` — Per-app webhook signature verification (e.g., Slack's signing secret)

---

## 3. Data Layer

### 3.1 ORM Stack

```
PostgreSQL ← Knex (query builder + migrations) ← Objection.js (ORM) ← Application Models
```

- **Knex** (`knexfile.js`) — Configured for PostgreSQL, connection pool 0-20, migrations in `src/db/migrations/`
- **Objection.js** — Built on top of Knex. Provides model classes, relation mappings, JSON schema validation, lifecycle hooks
- **Base Model** ([models/base.js](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/models/base.js)) — All models extend this. It provides:
  - `snakeCaseMappers()` — Auto-converts `camelCase` JS properties ↔ `snake_case` DB columns
  - `AjvValidator` with format validation (UUIDs, etc.)
  - Auto-timestamping: sets `createdAt`/`updatedAt` on insert/update

### 3.2 Core Data Model

```mermaid
erDiagram
    User ||--o{ Flow : owns
    User ||--o{ Connection : owns
    User ||--o{ Folder : owns
    Flow ||--o{ Step : contains
    Flow ||--o{ Execution : "runs as"
    Flow }o--o| Folder : "organized in"
    Step }o--o| Connection : "uses"
    Execution ||--o{ ExecutionStep : "tracks"
    ExecutionStep }o--|| Step : "references"
    
    User {
        uuid id
        string email
        string password
        uuid roleId
    }
    Flow {
        uuid id
        string name
        uuid userId
        uuid folderId
        boolean active
        integer executionInterval
        timestamp publishedAt
    }
    Step {
        uuid id
        uuid flowId
        string type "trigger | action"
        string appKey "e.g. slack"
        string key "e.g. sendMessage"
        uuid connectionId
        integer position
        json parameters
        string webhookPath
        string status "incomplete | completed"
    }
    Connection {
        uuid id
        string key "app key"
        string data "AES encrypted"
        json formattedData "decrypted in memory"
        boolean verified
        uuid userId
    }
    Execution {
        uuid id
        uuid flowId
        string internalId "dedup key"
        boolean testRun
    }
    ExecutionStep {
        uuid id
        uuid executionId
        uuid stepId
        string status "success | failure"
        json dataIn
        json dataOut
        json errorDetails
    }
```

### 3.3 Connection Encryption

The [Connection model](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/models/connection.js) encrypts credentials at rest:

- **`$beforeInsert` / `$beforeUpdate`** → `encryptData()` — Serializes `formattedData` to JSON, encrypts with AES using the `ENCRYPTION_KEY` env var, stores in the `data` column. Deletes `formattedData` from the object before DB write.
- **`$afterFind`** → `decryptData()` — Decrypts `data` back into `formattedData` when read from DB.

This means credentials never exist in plaintext in the database.

---

## 4. App Integration System

### 4.1 App Discovery

The [App model](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/models/app.js) is **not a database model** — it's a filesystem scanner. `App.list()` reads directories from `src/apps/` (and optionally `src/private-apps/`), filtering for directories that contain an `index.js` or `index.ee.js`. Enterprise apps are filtered out when no valid license is present.

### 4.2 App Definition Structure

Each app is defined via `defineApp()` and follows this convention (using [Slack](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/apps/slack/index.js) as an example):

```
apps/slack/
├── index.js              ← App definition (name, key, base URL, auth, actions, etc.)
├── assets/
│   └── favicon.svg       ← App icon
├── auth/
│   ├── index.js          ← Auth config (fields, type: oauth2/apikey/etc.)
│   ├── generate-auth-url.js    ← OAuth URL builder
│   ├── verify-credentials.js   ← Credential validation
│   └── is-still-verified.js    ← Periodic re-verification
├── actions/
│   ├── index.js          ← Registers all actions
│   ├── send-a-message-to-channel/
│   │   └── index.js      ← Action definition with substeps, arguments, and run()
│   └── send-a-direct-message/
│       └── ...
├── dynamic-data/         ← Functions that fetch dropdown options (e.g., list channels)
│   └── index.js
├── dynamic-fields/       ← Functions that return dynamic form fields
│   └── index.js
└── common/
    └── add-auth-header.js  ← beforeRequest interceptor
```

The `defineApp()` call produces a structured object with:
- **`beforeRequest`** — Array of Axios interceptors applied to every HTTP call to that app's API
- **`auth`** — Authentication lifecycle: `generateAuthUrl`, `verifyCredentials`, `isStillVerified`, `verifyWebhook`
- **`triggers`** / **`actions`** — Each has a `key`, `substeps` (UI form definitions with `arguments`), and a `run($)` function
- **`dynamicData`** — Functions that populate dropdown selectors at runtime (e.g., "list Slack channels")
- **`dynamicFields`** — Functions that dynamically add form fields based on prior selections

### 4.3 The `$` (Dollar) Global Variable

The [$](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/engine/global-variable.js) object is the **runtime context** injected into every trigger/action `run()` function. It's the primary API that app integrations program against:

```javascript
const $ = {
  auth: {
    data: { /* decrypted connection credentials */ },
    set: async (args) => { /* persist updated credentials */ },
  },
  http: /* Axios instance pre-configured with app's baseURL + beforeRequest interceptors */,
  flow: {
    id, lastInternalId,
    remoteWebhookId,            // for webhook triggers
    setRemoteWebhookId(id),     // for webhook registration
  },
  step: { id, appKey, parameters },
  nextStep: { id, appKey, parameters },
  execution: {
    id, testRun,
    exit: () => throw EarlyExitError  // stop execution early
  },
  webhookUrl,                   // the URL the webhook should register
  request,                      // incoming webhook request body

  // Trigger output:
  pushTriggerItem(item),        // push one item; throws AlreadyProcessedError for dedup
  triggerOutput: { data: [] },

  // Action output:
  setActionItem(item),          // set the action's result
  actionOutput: { data: { raw: null } },

  // Key-value storage scoped to the flow:
  datastore: {
    get({ key }),
    set({ key, value }),
  },
}
```

> [!IMPORTANT]
> The `$` object is what makes the app integration system work. Every `run($)` function receives it and uses `$.http` to call external APIs, `$.pushTriggerItem()` to emit trigger data, and `$.setActionItem()` to produce action results.

### 4.4 Deduplication

Trigger deduplication is handled through `internalId`:
1. Each trigger item has a `meta.internalId` (typically a record ID or timestamp from the external service)
2. `$.flow.lastInternalIds` loads the last 2000 execution internal IDs
3. `pushTriggerItem()` checks if the item was already processed; if so, throws `AlreadyProcessedError` which silently stops processing
4. In test mode, `EarlyExitError` is thrown after the first item to provide a sample

---

## 5. Execution Engine

### 5.1 Engine Entry Point

[Engine.run()](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/engine/index.js) orchestrates a complete flow execution:

```mermaid
flowchart TD
    A["Engine.run()"] --> B["buildFlowContext()"]
    B --> C["checkLimits() (Cloud billing)"]
    C --> D{Resume execution?}
    D -->|Yes| E["iterateSteps() from resumeStepId"]
    D -->|No| F["getInitialData()"]
    F --> G{Error?}
    G -->|Yes| H["processInitialDataError()"]
    G -->|No| I["For each data item"]
    I --> J["iterateSteps()"]
```

**Key behaviors:**

1. **Context building** — `buildFlowContext()` loads the flow, trigger step, action steps, trigger connection, trigger app, and trigger command
2. **Cloud limits** — `checkLimits()` checks if the user's subscription allows more executions
3. **Initial data fetching** — Calls the trigger's `run($)` function which populates `$.triggerOutput.data` via `pushTriggerItem()`
4. **Data iteration** — For actual runs, iterates all trigger items in reverse chronological order (oldest first). For test runs, takes only the first item.
5. **Resumable execution** — Supports pausing (via `delay` steps) and resuming from a specific step

### 5.2 Step Iteration

[iterateSteps()](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/engine/steps/iterate.js) processes steps sequentially:

```
Trigger Step → Action 1 → Action 2 → ... → Action N
```

For each step:
1. **Trigger processing** ([trigger/process.js](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/engine/trigger/process.js)):
   - Creates an `Execution` record
   - Creates an `ExecutionStep` with `status: 'success'` and the trigger's output data

2. **Action processing** ([action/process.js](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/engine/action/process.js)):
   - Builds action context (loads step, execution, app, connection, command)
   - Creates the `$` global variable
   - Loads prior execution steps for variable resolution
   - **Computes parameters** — `computeParameters()` resolves template variables like `{{step.<stepId>.fieldName}}` by looking up data from prior `ExecutionStep` records
   - Calls `command.run($)` — the action's implementation
   - Creates an `ExecutionStep` recording success/failure, dataIn, dataOut, and any error

**Special action handling during iteration:**
- **Filter step** — If `dataOut` is `null`, the flow stops (the data was filtered out)
- **Delay step** — Enqueues a new BullMQ job with the delay duration, execution resumes later from the next step via `Engine.runInBackground()`
- **Respond-with step** — For sync webhooks, returns the response body/status/headers directly to the HTTP caller

### 5.3 Variable Resolution

Step parameters can reference output from prior steps using the template syntax `{{step.<stepId>.<field>}}`. The `computeParameters()` helper resolves these by:
1. Loading all `ExecutionStep` records for the current execution
2. Finding the matching step's `dataOut`
3. Replacing template tokens with actual values

This is how data flows between steps — Step 2 can use `{{step.<step1Id>.email}}` to reference the email from Step 1's output.

---

## 6. Background Job System

### 6.1 Queue Architecture

```mermaid
graph LR
    subgraph Queues
        FQ["flow queue"]
        EQ["email queue"]
        DUQ["delete-user queue (EE)"]
        RCS["remove-cancelled-subscriptions (EE)"]
    end
    
    subgraph Workers
        FW["flow worker"]
        EW["email worker"]
        DUW["delete-user worker"]
        RCSW["subscriptions worker"]
    end
    
    FQ --> FW
    EQ --> EW
    DUQ --> DUW
    RCS --> RCSW
```

All queues use [generateQueue()](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/queues/queue.js) which wraps BullMQ's `Queue` class with Redis connection and error handling. Some queues use `runDaily` for scheduled jobs (cron: `0 1 * * *`).

### 6.2 Flow Worker

The [flow worker](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/workers/flow.js) is the most critical worker. It simply calls `Engine.run()` with the job data:

```javascript
const flowWorker = generateWorker('flow', async (job) => {
  await Engine.run({
    flowId: job.data.flowId,
    request: job.data.request,
    resumeStepId: job.data.resumeStepId,    // for delay resumption
    resumeExecutionId: job.data.resumeExecutionId,
    testRun: job.data.testRun,
    triggeredByRequest: job.data.triggeredByRequest,
  });
});
```

### 6.3 Flow Scheduling

When a flow is [activated](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/models/flow.js#L441-L493) (`updateStatus(true)`), two things can happen:

- **Polling triggers** — A repeatable BullMQ job is created with a cron pattern (1, 2, 5, 10, 15, 30, or 60 min intervals). CE users are locked to 15-minute intervals; EE users can choose. The cron triggers `Engine.run()` periodically.
- **Webhook triggers** — The trigger's `registerHook($)` is called, which typically makes an API call to the external service to register the webhook URL (e.g., creating a GitHub webhook). No BullMQ repeatable job is needed since the external service pushes data.

When deactivated, polling repeatable jobs are removed and `unregisterHook($)` is called for webhooks.

---

## 7. Frontend Architecture

### 7.1 Technology Stack

| Concern | Library |
|---|---|
| UI Framework | React 18 |
| Build Tool | Vite 6 |
| Component Library | MUI (Material UI) v5 + MUI Joy |
| State / Data Fetching | TanStack React Query v5 |
| Routing | React Router v6 |
| Flow Editor Canvas | React Flow (`@xyflow/react` v12) |
| Forms | React Hook Form + Yup validation |
| Rich Text | Slate.js |
| i18n | React Intl |
| Notifications | Notistack |

### 7.2 Route Structure

[routes.jsx](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/web/src/routes.jsx) defines the app topology:

- **Public routes** (wrapped in `PublicLayout`) — Login, Signup, Forgot/Reset Password, Accept Invitation, Installation
- **Authenticated routes** (wrapped in `Layout`) — Flows, Executions, Applications, Settings, Notifications
- **Enterprise-only routes** (conditionally rendered based on `isEnterprise`) — Forms, Agents, MCP Servers
- **Editor** — Separate route set for the visual flow builder (`/editor/*`)
- **Admin settings** — Nested routes under `AdminSettingsLayout`

The root `/` redirects to `/flows` if authenticated, `/login` otherwise.

### 7.3 Data Flow (Frontend ↔ Backend)

```mermaid
sequenceDiagram
    participant UI as React Component
    participant Hook as useQuery Hook
    participant RQ as React Query Cache
    participant API as Backend REST API
    participant DB as PostgreSQL

    UI->>Hook: useFlows()
    Hook->>RQ: Check cache
    RQ-->>Hook: Cache miss
    Hook->>API: GET /api/v1/flows
    API->>DB: Flow.find(...)
    DB-->>API: rows
    API-->>Hook: JSON response
    Hook->>RQ: Cache result
    RQ-->>UI: Render data
```

The frontend uses custom hooks (in `src/hooks/`) that wrap TanStack Query's `useQuery`/`useMutation` to call the REST API. Query invalidation is used for cache management after mutations.

---

## 8. Authentication & Authorization

### 8.1 Authentication

- **JWT-based** — Passport.js with JWT strategy. Tokens are issued on login and validated on every API request.
- **SAML SSO** (EE) — The `saml-auth-provider.ee.js` model + `@node-saml/passport-saml` handle enterprise SSO.
- **Password hashing** — bcrypt

### 8.2 Authorization (RBAC)

- **CASL** (`@casl/ability`) — Ability-based authorization. Both backend and frontend use it.
- **Models**: `Role` → has many `Permission` → defines `action` (create/read/update/delete) + `subject` (Flow, Connection, etc.) + `conditions`
- Role mappings (EE) map SAML groups to internal roles

---

## 9. End-to-End Flow Execution Walkthrough

Here's what happens when a polling-triggered Slack flow fires:

```mermaid
sequenceDiagram
    participant BQ as BullMQ Scheduler
    participant W as Worker Process
    participant E as Engine.run()
    participant SlackAPI as Slack API
    participant DB as PostgreSQL

    BQ->>W: Repeatable job fires (every 15 min)
    W->>E: Engine.run({ flowId })
    E->>DB: Load flow, trigger step, action steps
    E->>E: buildFlowContext()
    E->>E: getInitialData()
    
    Note over E,SlackAPI: Trigger's run($) executes
    E->>SlackAPI: $.http.get('/conversations.history')
    SlackAPI-->>E: New messages
    E->>E: $.pushTriggerItem() for each message
    Note over E: Dedup via lastInternalIds
    
    loop Each new message (oldest first)
        E->>DB: Create Execution record
        E->>DB: Create ExecutionStep (trigger, success)
        
        loop Each action step
            E->>E: computeParameters() — resolve {{step.xxx.field}}
            E->>E: action.run($)
            Note over E: e.g., send email, post to another channel
            E->>DB: Create ExecutionStep (action, success/failure)
        end
    end
```

---

## 10. Configuration & Environment

Key config is centralized in [config/app.js](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/config/app.js) and loaded from environment variables:

| Variable | Purpose |
|---|---|
| `ENCRYPTION_KEY` | AES key for encrypting connection credentials |
| `WEBHOOK_SECRET_KEY` | Signing key for webhook verification |
| `APP_SECRET_KEY` | JWT signing secret |
| `POSTGRES_HOST/PORT/DATABASE/USERNAME/PASSWORD` | Database connection |
| `REDIS_HOST/PORT` | Redis connection for BullMQ |
| `APP_ENV` | `production` / `development` / `test` |
| `HOST`, `PORT`, `PROTOCOL` | Base URL construction |

---

## 11. Enterprise vs Community Licensing

The codebase uses a **file-naming convention** to separate licenses:

- Files with `.ee.` in the name → Enterprise License
- All other files → AGPL-3.0

Enterprise features are guarded at runtime by `checkIsEnterprise` middleware and `hasValidLicense()` checks. EE features include:
- AI Agents (LangChain + Anthropic/OpenAI integration)
- MCP Server/Client support
- SAML SSO
- Forms (public-facing form triggers)
- Templates
- API Tokens
- Subscriptions/Billing (Paddle integration)
- Custom role mappings
- Usage data tracking
