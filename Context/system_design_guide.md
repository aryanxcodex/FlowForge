# System Design Concepts — Learned Through Automatisch

This guide teaches you core system design concepts by showing you exactly where and how they appear in the Automatisch codebase. Every concept is paired with a real file or pattern you can go inspect yourself.

---

## Table of Contents

1. [Client-Server Architecture](#1-client-server-architecture)
2. [Separation of Concerns (Layered Architecture)](#2-separation-of-concerns-layered-architecture)
3. [REST API Design](#3-rest-api-design)
4. [Message Queues & Asynchronous Processing](#4-message-queues--asynchronous-processing)
5. [Database Design & ORM](#5-database-design--orm)
6. [Encryption at Rest](#6-encryption-at-rest)
7. [Authentication & Authorization](#7-authentication--authorization)
8. [The Plugin/Integration System (Open-Closed Principle)](#8-the-pluginintegration-system-open-closed-principle)
9. [Webhooks (Event-Driven Architecture)](#9-webhooks-event-driven-architecture)
10. [Polling vs Push](#10-polling-vs-push)
11. [Middleware Pattern](#11-middleware-pattern)
12. [Background Workers](#12-background-workers)
13. [Idempotency & Deduplication](#13-idempotency--deduplication)
14. [Monorepo & Service Boundaries](#14-monorepo--service-boundaries)
15. [Caching & Data Stores](#15-caching--data-stores)
16. [Horizontal Scaling](#16-horizontal-scaling)

---

## 1. Client-Server Architecture

### The Concept

The most fundamental pattern in system design. You split your application into two parts:

- **Client** — What the user interacts with (a web browser, mobile app, etc.). It sends *requests*.
- **Server** — Lives on a remote machine. It receives requests, does the work, and sends back *responses*.

They communicate over **HTTP** (the protocol your browser uses).

```
┌─────────┐       HTTP Request        ┌─────────┐
│  Client  │  ──────────────────────►  │  Server  │
│ (Browser)│  ◄──────────────────────  │ (Node.js)│
└─────────┘       HTTP Response       └─────────┘
```

### In Automatisch

Automatisch uses this pattern exactly:

| Role | Technology | Location |
|------|-----------|----------|
| **Client** | React single-page app (SPA) | [packages/web/](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/web) |
| **Server** | Express.js (Node.js) | [packages/backend/](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend) |

The React app runs in your browser. When you click "Create Flow", the browser sends an HTTP POST request to the Express server. The server creates the flow in the database and sends back the result.

> [!TIP]
> **Why not just one app?** Because separation lets you scale them independently, replace the frontend without touching the backend, and have multiple clients (web, mobile, CLI) all talking to the same server.

---

## 2. Separation of Concerns (Layered Architecture)

### The Concept

Instead of dumping all code into one giant file, you organize it into **layers**, where each layer has a single responsibility:

```
┌─────────────────────────┐
│    Routes (URLs)        │  ← "Which URL maps to which function?"
├─────────────────────────┤
│    Controllers          │  ← "What should happen when this URL is hit?"
├─────────────────────────┤
│    Models (Business     │  ← "What are the rules & data structures?"
│    Logic + Data)        │
├─────────────────────────┤
│    Database             │  ← "Where is data stored?"
└─────────────────────────┘
```

A request flows **top to bottom**. Each layer only talks to the layer directly below it.

### In Automatisch

The backend is organized exactly this way:

```
src/
├── routes/          ← Layer 1: Maps URLs to controller functions
│   └── api/v1/flows.js    →  "GET /api/v1/flows → getFlows controller"
│
├── controllers/     ← Layer 2: Receives request, calls model, returns response
│   └── api/v1/flows/get-flows.js
│
├── serializers/     ← Formats model data into JSON for the API response
│   └── flow.js
│
├── models/          ← Layer 3: Business logic + database interaction
│   └── flow.js          →  "Flow has steps, belongs to user, can be activated..."
│
└── db/              ← Layer 4: Database migrations and schema
    └── migrations/
```

**Why this matters:** If you want to change how flows are returned in the API, you only modify the serializer. If you want to change what "activating a flow" means, you only modify the model. Each change is isolated.

> [!NOTE]
> This pattern is sometimes called **MVC** (Model-View-Controller). In Automatisch, the "View" is the React frontend, the "Controller" is the Express controllers, and the "Model" is the Objection.js models.

---

## 3. REST API Design

### The Concept

**REST** (Representational State Transfer) is a convention for designing URLs and HTTP methods so that your API is predictable and consistent. The core idea:

- URLs represent **resources** (nouns, not verbs): `/flows`, `/users`, `/connections`
- **HTTP methods** represent actions:

| Method | Meaning | Example |
|--------|---------|---------|
| `GET` | Read | `GET /api/v1/flows` — list all flows |
| `POST` | Create | `POST /api/v1/flows` — create a new flow |
| `PATCH` | Update | `PATCH /api/v1/flows/:id` — update a flow |
| `DELETE` | Delete | `DELETE /api/v1/flows/:id` — delete a flow |

### In Automatisch

Look at [routes/api/](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/routes/api) — you'll see routes organized by resource:

```
/api/v1/flows              GET    → List flows
/api/v1/flows              POST   → Create flow
/api/v1/flows/:id          GET    → Get one flow
/api/v1/flows/:id          PATCH  → Update flow
/api/v1/flows/:id          DELETE → Delete flow
/api/v1/flows/:id/steps    GET    → Get steps of a flow (nested resource)
```

The `/api/v1/` prefix is **versioning** — it lets them introduce a `/api/v2/` in the future without breaking existing clients.

> [!TIP]
> **REST is not a rigid standard — it's a set of conventions.** The key insight is: if your API uses nouns for URLs and HTTP methods for actions, anyone can guess how to use it without reading documentation.

---

## 4. Message Queues & Asynchronous Processing

### The Concept

Some work takes too long to do while the user is waiting. Imagine clicking "Run Flow" and having to wait 30 seconds while the server talks to Slack, Gmail, and Google Sheets. Bad experience.

**Message queues** solve this by splitting work into two parts:

```
┌─────────┐          ┌──────────┐          ┌─────────┐
│  Client  │ Request  │  Server  │ Enqueue  │  Queue   │
│          │ ──────►  │          │ ──────►  │ (Redis)  │
│          │ ◄──────  │          │          │          │
│          │ "OK, got │          │          │          │
│          │ it!"     │          │          └────┬─────┘
│          │          │          │               │
│          │          │          │          ┌────▼─────┐
│          │          │          │          │  Worker   │
│          │          │          │          │ (does the │
│          │          │          │          │ real work)│
└─────────┘          └──────────┘          └──────────┘
```

1. Client sends request
2. Server says "Got it!" **immediately** (fast response)
3. Server puts a **message** (a small JSON blob describing the work) into a **queue**
4. A **worker** process picks up the message and does the slow work in the background

### In Automatisch

Automatisch uses **BullMQ** (a Node.js job queue library) backed by **Redis**:

- **Enqueueing** happens in [engine/index.js](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/engine/index.js) via `Engine.runInBackground()`:
  ```javascript
  // "I don't want to run this flow right now. Put it on the queue."
  await flowQueue.add('execute-flow', {
    flowId,
    request,
    testRun,
  });
  ```

- **Queue definition** is in [queues/flow.js](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/queues/flow.js) — wraps BullMQ's `Queue` class

- **Worker consumption** is in [workers/flow.js](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/workers/flow.js):
  ```javascript
  // "I'm a worker. I'll pick up jobs and run them."
  const flowWorker = generateWorker('flow', async (job) => {
    await Engine.run({ flowId: job.data.flowId, ... });
  });
  ```

> [!IMPORTANT]
> **Why Redis?** Queues need a broker — something that holds messages between the producer (server) and consumer (worker). Redis is fast, simple, and perfect for this. It's like a post office holding letters until someone picks them up.

**The benefit:** The server responds instantly to the user. The actual flow execution (which might take seconds or minutes) happens in the Worker process, completely independently.

---

## 5. Database Design & ORM

### The Concept

Applications need to **persist data** — save it so it survives server restarts. The standard solution is a **relational database** (like PostgreSQL) that stores data in **tables** with **rows** and **columns**.

An **ORM** (Object-Relational Mapper) is a library that lets you work with database tables as if they were JavaScript objects, instead of writing raw SQL:

```javascript
// Without ORM (raw SQL):
await db.query('SELECT * FROM flows WHERE user_id = $1', [userId]);

// With ORM (Objection.js):
await Flow.query().where('userId', userId);
```

### In Automatisch

The database stack is:

```
PostgreSQL  ←  Knex (SQL query builder + migrations)  ←  Objection.js (ORM)  ←  Models
```

**Models** define the shape of your data. Look at [models/flow.js](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/models/flow.js):

```javascript
class Flow extends Base {
  static tableName = 'flows';       // This class maps to the 'flows' table

  static jsonSchema = {              // Validation rules
    type: 'object',
    required: ['name'],
    properties: {
      id: { type: 'string', format: 'uuid' },
      name: { type: 'string', minLength: 1 },
      active: { type: 'boolean' },
      // ...
    },
  };

  // Relationships:
  static relationMappings = () => ({
    steps: {                         // A Flow HAS MANY Steps
      relation: Base.HasManyRelation,
      modelClass: Step,
      join: { from: 'flows.id', to: 'steps.flow_id' },
    },
    user: {                          // A Flow BELONGS TO a User
      relation: Base.HasOneRelation,
      modelClass: User,
      join: { from: 'flows.user_id', to: 'users.id' },
    },
  });
}
```

### Relationships Explained

Databases express relationships between entities:

| Relationship | Meaning | Automatisch Example |
|---|---|---|
| **One-to-Many** | One parent has many children | One `User` owns many `Flows` |
| **One-to-One** | One record links to exactly one other | One `Flow` has one `triggerStep` |
| **Many-to-Many** | Records on both sides relate to multiple on the other | Not prominently used here |

```
User (1) ──────► (Many) Flow (1) ──────► (Many) Step
                         │                        │
                         ▼                        ▼
                  (Many) Execution          Connection
                         │
                         ▼
                  (Many) ExecutionStep
```

### Migrations

**Migrations** are versioned scripts that evolve your database schema over time (add tables, add columns, rename things). They live in `src/db/migrations/` and run in order. Think of them like "git for your database schema."

> [!TIP]
> **Why not just modify the database directly?** Because every developer (and every server) needs to have the exact same database structure. Migrations ensure that. You run `yarn db:migrate` and your database is brought up to the latest version.

---

## 6. Encryption at Rest

### The Concept

**Encryption at rest** means data is encrypted when it's stored in the database, so even if someone steals the database dump, they can't read the sensitive data.

```
                    Encrypt                         Decrypt
User's API key  ──────────►  "aX7j$k..." (stored)  ──────────►  User's API key
                              in database                        in application
```

### In Automatisch

The [Connection model](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/models/connection.js) stores credentials (OAuth tokens, API keys, passwords) for third-party services. Here's how it works:

```javascript
// BEFORE saving to database:
encryptData() {
  this.data = AES.encrypt(
    JSON.stringify(this.formattedData),    // The actual credentials
    appConfig.encryptionKey               // Secret key from environment
  ).toString();
  delete this.formattedData;              // Remove plaintext from object
}

// AFTER reading from database:
decryptData() {
  this.formattedData = JSON.parse(
    AES.decrypt(this.data, appConfig.encryptionKey).toString(enc)
  );
}
```

This is triggered automatically by Objection.js lifecycle hooks:
- `$beforeInsert` and `$beforeUpdate` → encrypt
- `$afterFind` → decrypt

The application works with `formattedData` (plaintext), but only `data` (ciphertext) ever touches the database.

> [!CAUTION]
> The `ENCRYPTION_KEY` environment variable is the secret that protects all credentials. If you lose it, you can't decrypt any existing connections. If it leaks, all stored credentials are compromised.

---

## 7. Authentication & Authorization

### The Concept

Two different questions:
- **Authentication (AuthN):** "Who are you?" → Login, prove your identity
- **Authorization (AuthZ):** "What are you allowed to do?" → Check permissions

### In Automatisch

**Authentication** uses **JWT (JSON Web Tokens)**:

```
1. User sends email + password to /api/v1/login
2. Server verifies password (bcrypt hash comparison)
3. Server creates a JWT — a signed token containing { userId, email, role }
4. Client stores the JWT and sends it with every future request:
   Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
5. Server verifies the JWT signature on each request (via Passport.js middleware)
```

A JWT is like a **tamper-proof ID badge**. The server signs it with a secret key (`APP_SECRET_KEY`), so it can verify the badge is genuine without needing to look anything up in a database.

**Authorization** uses **CASL** (an ability-based authorization library):

```javascript
// A "Role" has "Permissions" that describe what actions are allowed:
{
  role: "Admin",
  permissions: [
    { action: "create", subject: "Flow" },
    { action: "delete", subject: "User" },
    // ...
  ]
}

// In code, before doing something:
if (ability.can('delete', 'Flow')) {
  // proceed
} else {
  // 403 Forbidden
}
```

> [!NOTE]
> Both the frontend and backend use CASL. The frontend uses it to **hide UI elements** a user can't access (e.g., no "Delete" button if you lack permission). The backend uses it to **actually enforce** the rules — because you can never trust the client.

---

## 8. The Plugin/Integration System (Open-Closed Principle)

### The Concept

The **Open-Closed Principle** states: software should be **open for extension** but **closed for modification**. In other words, you should be able to add new features without changing existing code.

A **plugin system** achieves this. You define a common interface, and new plugins just "plug in" by following that interface.

### In Automatisch

The 92 app integrations (Slack, Gmail, GitHub, etc.) are a plugin system. Each app is a directory under `src/apps/` that follows a strict convention:

```
apps/slack/
├── index.js          ← Registers itself: name, key, icon, auth, actions, triggers
├── auth/             ← How to authenticate with Slack
├── actions/          ← Things you can DO in Slack (send message, find user)
├── dynamic-data/     ← Functions to fetch dropdown options (list channels)
└── assets/           ← App icon
```

**To add a new integration**, you:
1. Create a new directory under `apps/`
2. Implement the required interface (`index.js` with `defineApp(...)`)
3. That's it. No changes to any existing file.

The [App model](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/models/app.js) auto-discovers apps by scanning the filesystem:

```javascript
static async list() {
  // Just reads directory names from src/apps/
  const directories = fs.readdirSync(this.folderPath).filter(/* has index.js */);
  return directories.sort();
}
```

Every action follows the same contract — it has a `run($)` function that receives the context:

```javascript
// Every action in every app looks like this:
export default {
  key: 'sendMessage',
  name: 'Send a Message',
  run: async ($) => {
    const response = await $.http.post('/chat.postMessage', {
      channel: $.step.parameters.channel,
      text: $.step.parameters.message,
    });
    $.setActionItem({ raw: response.data });
  }
};
```

> [!TIP]
> **This is one of the most important design patterns in the codebase.** It's why Automatisch can have 92 integrations without the codebase becoming unmanageable. Each integration is self-contained and follows the same structure.

---

## 9. Webhooks (Event-Driven Architecture)

### The Concept

Instead of repeatedly asking "has anything changed?" (polling), you tell the other service: **"Call me when something happens."** That callback URL is called a **webhook**.

```
Traditional (Polling):
Your Server ──► Slack: "New messages?"    (every minute, wasteful)
Your Server ──► Slack: "New messages?"
Your Server ──► Slack: "New messages?"

Webhook (Event-Driven):
Your Server ──► Slack: "Here's my URL. Call me when there's a new message."
                Slack: "OK."
                       ... time passes ...
Slack ──► Your Server: "POST /webhooks/flows/abc123  { message: '...' }"
```

### In Automatisch

The [webhook routes](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/routes/webhooks.js) handle incoming webhook calls:

```
POST /webhooks/flows/:flowId       ← Async: enqueue for background processing
POST /webhooks/flows/:flowId/sync  ← Sync: process immediately, return result
```

When a flow with a webhook trigger is **activated**, the system registers the webhook with the external service:

```javascript
// In flow.js, updateStatus(true):
if (trigger.type === 'webhook' && trigger.registerHook) {
  await trigger.registerHook($);  // Calls Slack/GitHub API to register the webhook URL
}
```

When **deactivated**, it unregisters:
```javascript
if (trigger.unregisterHook) {
  await trigger.unregisterHook($);  // Tells the external service to stop sending events
}
```

> [!NOTE]
> **Sync vs Async webhooks** are a design decision. Async webhooks return `200 OK` immediately and process in the background — good for most cases. Sync webhooks wait for the full flow to execute and return the result — necessary when you need to respond to the caller (e.g., a Twilio voice call expecting a response).

---

## 10. Polling vs Push

### The Concept

Two fundamental approaches to detecting changes:

| Approach | How it works | Pros | Cons |
|----------|-------------|------|------|
| **Polling** | Periodically ask "anything new?" | Simple, works with any API | Wastes resources, delayed detection |
| **Push (Webhook)** | Get notified when something happens | Real-time, efficient | Requires the external service to support it |

### In Automatisch

Both approaches coexist. The choice depends on what the external service supports:

**Polling triggers** (e.g., RSS feeds, some APIs that don't support webhooks):
```javascript
// When flow is activated, a repeating BullMQ job is created:
await Engine.runInBackground({
  flowId: this.id,
  repeat: { pattern: '*/15 * * * *' },  // every 15 minutes
});
```

Every 15 minutes, the Worker picks up this job, calls the trigger's `run($)`, and checks for new data. The [deduplication system](#13-idempotency--deduplication) ensures items aren't processed twice.

**Webhook/Push triggers** (e.g., Slack, GitHub, Stripe):
- The trigger's `registerHook()` tells the external service to POST to Automatisch's webhook URL
- No repeating job needed — the external service initiates the call
- Much more efficient and real-time

The execution interval (1, 2, 5, 10, 15, 30, or 60 minutes) is configurable per flow but **capped at 15 minutes for Community Edition** users. Enterprise users can poll as frequently as every minute.

---

## 11. Middleware Pattern

### The Concept

**Middleware** are functions that sit between the incoming request and your actual handler. They form a **pipeline** (or chain) — each middleware can:
- Inspect or modify the request
- Inspect or modify the response
- Decide to pass to the next middleware or stop the chain

```
Request ──► [Logging] ──► [Auth Check] ──► [Parse Body] ──► [Your Handler] ──► Response
```

Think of it like a **security checkpoint at an airport**: your "request" (passenger) passes through multiple checkpoints (ID check, metal detector, bag scan) before reaching the gate (handler).

### In Automatisch

The Express middleware stack in [app.js](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/app.js) runs in this exact order for every request:

```javascript
// 1. Error tracking
Sentry.attachRequestHandler(app);

// 2. Logging — records every HTTP request
app.use(morgan);

// 3. Body parsing — converts raw request body into req.body
app.use(express.json({ limit: '1mb' }));

// 4. CORS — controls which domains can call this API
app.use(cors(corsOptions));

// 5. Authentication — validates JWT tokens
configurePassport(app);

// 6. Routes — the actual API handlers
app.use('/', router);

// 7. Error handling — catches and formats errors
app.use(errorHandler);
```

**Order matters!** You need to parse the body before you can authenticate (because the token might be in the body). You need to authenticate before the handler runs (so the handler knows who's calling).

Webhook routes have their own specialized middleware:
```javascript
// Each webhook request goes through:
router.post('/flows/:flowId',
  checkIsQuotaExceeded,    // 1. Is this user over their execution limit?
  verifyWebhookRequest,    // 2. Is this webhook signature valid?
  webhookHandler            // 3. Actually process the webhook
);
```

> [!TIP]
> **Middleware is composable.** You can mix and match middleware per route. Some routes need auth, some don't (like the login endpoint). This lets you build complex request processing pipelines from simple, reusable pieces.

---

## 12. Background Workers

### The Concept

A **worker** is a separate process (not the web server) that handles tasks asynchronously. The web server's job is to respond to users quickly. The worker's job is to do the heavy lifting.

```
┌──────────────┐                    ┌──────────────┐
│  Web Server  │ ◄── User clicks    │   Worker     │ ◄── Processes jobs
│  (fast)      │     "Run Flow"     │   (slow)     │     in background
│              │                    │              │
│ Responds:    │                    │ Does:        │
│ "Got it!"    │   ─── Queue ───►   │ - Call APIs  │
│              │                    │ - Send emails│
│              │                    │ - Run flows  │
└──────────────┘                    └──────────────┘
```

### In Automatisch

The [worker process](file:///c:/Users/FifaM/WebstormProjects/automatisch/packages/backend/src/worker.js) runs independently and has four workers:

```javascript
const workers = [
  emailWorker,       // Sends transactional emails (password reset, etc.)
  flowWorker,        // Executes flow automations (the big one)
  deleteUserWorker,  // Cleans up user data on account deletion (EE)
];
```

The **flow worker** is the most important:

```javascript
// workers/flow.js
const flowWorker = generateWorker('flow', async (job) => {
  // job.data contains { flowId, request, testRun, ... } 
  await Engine.run(job.data);
});
```

It's beautifully simple: pick up a job, call `Engine.run()`, done. All the complexity lives in the engine, not in the worker itself. This is good **separation of concerns** — the worker is just a job runner.

**Workers also handle scheduled jobs.** When you activate a flow with a polling trigger, a **repeatable job** is created in BullMQ with a cron pattern. The worker picks it up on schedule, just like any other job.

---

## 13. Idempotency & Deduplication

### The Concept

**Idempotency** means: doing the same operation twice produces the same result as doing it once. It answers the question: *"What if we accidentally process the same event twice?"*

**Deduplication** is the mechanism to prevent double-processing. You track what you've already processed, and skip duplicates.

### In Automatisch

Every trigger item has a `meta.internalId` (e.g., a message ID, a record ID). The engine uses this for deduplication:

```javascript
// In global-variable.js:
const lastInternalIds = await flow.lastInternalIds(2000);  // Load last 2000 processed IDs

pushTriggerItem: (triggerItem) => {
  if (isAlreadyProcessed(triggerItem.meta.internalId) && !$.execution.testRun) {
    throw new AlreadyProcessedError();  // Skip it!
  }
  $.triggerOutput.data.push(triggerItem);
}
```

**How the flow looks:**
1. Polling trigger runs → fetches last 50 messages from Slack
2. For each message, checks: "Have I seen this `internalId` before?"
3. If yes → skip (throw `AlreadyProcessedError`)
4. If no → process it, and the `internalId` gets stored as part of the `Execution` record
5. Next poll → those IDs are in the "already processed" set

> [!IMPORTANT]
> **Why 2000?** It's a rolling window. If you stored all IDs forever, the lookup set would grow unboundedly. 2000 is a balance between memory efficiency and coverage. As long as a polling interval doesn't produce more than 2000 new items at once, deduplication works perfectly.

---

## 14. Monorepo & Service Boundaries

### The Concept

A **monorepo** is a single Git repository containing multiple distinct projects. The opposite is a **polyrepo** where each project has its own repository.

**Service boundaries** are the lines you draw around different parts of your system. Even within a monorepo, each package is its own "service" with its own dependencies and build process.

### In Automatisch

```
automatisch/                 ← One Git repo
├── packages/
│   ├── backend/            ← Independent Node.js server (its own package.json, yarn.lock)
│   ├── web/                ← Independent React app (its own package.json, yarn.lock)
│   ├── docs/               ← Independent docs site
│   └── e2e-tests/          ← Independent test suite
├── docker-compose.yml       ← Orchestrates everything
└── .yarnrc                  ← Yarn workspaces config
```

Each package is **independently deployable** — the backend could run on one server and the frontend on another. The `docker-compose.yml` brings them together for easy local development, but in production they could be split across different infrastructure.

**The boundary between frontend and backend is the REST API.** The frontend knows nothing about PostgreSQL, Objection.js models, or BullMQ. It only knows HTTP endpoints. You could replace the entire React frontend with a mobile app and the backend wouldn't notice.

---

## 15. Caching & Data Stores

### The Concept

Different types of data need different storage strategies:

| Storage Type | Use Case | Speed | Durability |
|---|---|---|---|
| **Database (PostgreSQL)** | Primary data (users, flows) | Moderate | Permanent |
| **In-memory store (Redis)** | Queues, caches, sessions | Very fast | Volatile (lost on restart) |
| **Filesystem** | App definitions, assets, uploads | Slow | Permanent |

### In Automatisch

```mermaid
graph TD
    PG["PostgreSQL<br/>─────────────<br/>Users, Flows, Steps,<br/>Executions, Connections"]
    Redis["Redis<br/>─────────────<br/>BullMQ job queue<br/>(no caching role)"]
    FS["Filesystem<br/>─────────────<br/>App definitions (src/apps/)<br/>Uploaded assets (storage/)"]
    
    PG --- |"Reads/Writes via ORM"| Backend
    Redis --- |"Enqueue/Dequeue jobs"| Backend
    FS --- |"fs.readdirSync()"| Backend
```

> [!NOTE]
> **Notably, Automatisch does NOT use Redis for caching.** Redis is used purely as a BullMQ backing store. This is a deliberate simplicity choice — the application's data access patterns don't require a cache layer. The ORM hits PostgreSQL directly for every read, which is fine at this scale.

---

## 16. Horizontal Scaling

### The Concept

**Vertical scaling** = make your one server bigger (more CPU, more RAM).
**Horizontal scaling** = add more servers running the same code.

```
Vertical:                    Horizontal:
┌────────────┐              ┌────────┐ ┌────────┐ ┌────────┐
│            │              │Server 1│ │Server 2│ │Server 3│
│ BIG SERVER │              └────────┘ └────────┘ └────────┘
│            │                  ▲          ▲          ▲
└────────────┘                  └──────────┼──────────┘
                                     Load Balancer
```

### In Automatisch

The architecture is **designed for horizontal scaling**:

1. **Main process (API server)** — Stateless (no session storage). You can run 5 copies behind a load balancer. They all read from the same PostgreSQL database.

2. **Worker process** — Stateless. You can run 10 workers. BullMQ ensures each job is picked up by exactly one worker (no duplicate execution). More workers = more flows processed in parallel.

3. **PostgreSQL** — Shared database. Single source of truth.

4. **Redis** — Shared queue. All workers consume from the same Redis instance.

```
                           ┌─────────────┐
                      ┌───►│  API Server  │
                      │    └──────┬───────┘
┌──────┐              │           │
│Client│──►Load───────┤    ┌──────▼───────┐
│      │   Balancer   ├───►│  API Server  │──► PostgreSQL
└──────┘              │    └──────┬───────┘         ▲
                      │           │                 │
                      └───►┌──────▼───────┐         │
                           │  API Server  │         │
                           └──────────────┘         │
                                                    │
                           ┌──────────────┐         │
                      ┌───►│   Worker     │─────────┤
    Redis (Queue) ────┤    └──────────────┘         │
                      │    ┌──────────────┐         │
                      └───►│   Worker     │─────────┘
                           └──────────────┘
```

> [!TIP]
> **The key enabler of horizontal scaling is statelessness.** The API server doesn't store anything in memory between requests — no sessions, no local caches that would get out of sync. Everything is in PostgreSQL or Redis, which are shared by all instances.

---

## Summary: How It All Fits Together

Here's the 30-second version of how all these concepts combine in Automatisch:

1. A **React client** talks to an **Express server** via a **REST API** (Client-Server, REST)
2. Requests pass through **middleware** for logging, body parsing, and **JWT authentication** (Middleware, AuthN)
3. **Controllers** delegate to **Models** which talk to **PostgreSQL** via an **ORM** (Layered Architecture, Database)
4. Credentials are **AES-encrypted** before storage (Encryption at Rest)
5. **CASL** checks if the user has permission (Authorization/RBAC)
6. Flow executions are put on a **BullMQ queue** in **Redis** (Message Queues)
7. A separate **Worker process** picks up jobs and executes flows (Background Workers)
8. Triggers work via **polling** (repeatable cron jobs) or **webhooks** (push-based) (Polling vs Push)
9. **Deduplication** via `internalId` prevents double-processing (Idempotency)
10. New integrations are added by creating a directory under `src/apps/` (Plugin System, Open-Closed Principle)
11. The whole thing runs in a **monorepo** with **Docker Compose** (Monorepo, Service Boundaries)
12. The architecture is **stateless and horizontally scalable** (Scaling)
