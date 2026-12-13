# NEXUS ULTRA CODE — Architecture Documentation (v0.1 Alpha)

## 1. High-Level System Architecture

```
┌────────────────────────────────────────────────────────────────────────────┐
│                        JETPACK COMPOSE PRESENTATION                        │
│  Persistent Command Header (Status Pill + Red EMERGENCY STOP / RESET)      │
│  [Home / Chat]  [Control Center]  [Model Hub]  [Task Manager]  [Settings]  │
└───────────────────────────────┬──────────────────────────┬─────────────────┘
                                │ StateFlow / Intents      │ Direct Hard Override
                                ▼                          ▼
┌──────────────────────────────────────────┐   ┌─────────────────────────────┐
│             AI AGENT ENGINE              │   │  EMERGENCY STOP CONTROLLER  │
│  VisionEngine ──► PlanningEngine         │◄──┤  • Cancels Coroutine Jobs   │
│       ▲                 │                │   │  • Cancels OkHttp Calls     │
│       │                 ▼                │   │  • Invokes Stop Listeners   │
│  Verification ◄── ActionEngine           │   │  • Locks Until User Reset   │
│  & Recovery       & ActionValidator      │   └─────────────────────────────┘
│       ▲                 │                │
│       └──────MemoryEngine (Room)─────────┘
└────────┬─────────────────────┬───────────┘
         │ Structured Prompts  │ Validated Tool Calls
         ▼                     ▼
┌─────────────────────┐  ┌───────────────────────────────────────────────────┐
│  AI PROVIDER LAYER  │  │           ANDROID-NATIVE CONTROL LAYER            │
│  • GeminiProvider   │  │  • NexusAccessibilityService (Tree + Gestures)    │
│  • OpenAiCompatible │  │  • ScreenCaptureService (MediaProjection API14+)  │
│    (Groq/OpenAI/3P) │  │  • AutomationForegroundService (specialUse + Stop)│
│  • Keystore Vault   │  │  • AppLauncher (PackageManager + Intent APIs)     │
│    (AES-256-GCM)    │  │  • PrivacyRedactor (Masks Passwords/OTP/Payment)  │
└─────────────────────┘  └───────────────────────────────────────────────────┘
```

## 2. Module Responsibilities

### Security & Privacy (`com.example.security`)
- `EmergencyStopController`: Process-wide singleton atomic gate (`StateFlow<EmergencyStopState>`). Independent of any AI provider or network call. Any registered coroutine `Job` or OkHttp `Call` is immediately cancelled when triggered, and all subsequent automation or API actions remain blocked until `resetByUser()` is explicitly invoked.
- `AndroidKeystoreVault`: Generates a non-exportable 256-bit AES-GCM secret key inside `AndroidKeyStore` and stores only encrypted ciphertext + IV in private preferences. `allowBackup="false"` is enforced in `AndroidManifest.xml`.
- `PrivacyRedactor`: Inspects `AccessibilityNodeInfo.isPassword`, hint texts, view IDs, content descriptions, and regex patterns for OTPs and payment cards. Also blocks protected packages (`com.android.systemui`, permission controllers, package installers, and password managers).

### AI Provider Layer (`com.example.ai`)
- `AiProvider`: Unified interface for `testConnection`, `streamChat`, and `complete`.
- `AiProviderRegistry`: Extensible registry keyed by `AiProviderType`, pre-populated with `GEMINI`, `GROQ`, `OPENAI`, and `OPENAI_COMPATIBLE`.
- `OpenAiCompatibleProvider` & `GeminiProvider`: OkHttp-based REST and SSE streaming clients with clear HTTP status diagnostics (400/401/403/404/429/5xx) and `EmergencyStopController` call registration.

### Agent Engine (`com.example.agent`)
- `AgentToolCall` & `ToolCallParser`: Strict sealed command vocabulary preventing arbitrary code/command execution.
- `ActionValidator`: Enforces Emergency Stop locks, display bounds checks, protected-package denial, credential-field denial, and sensitive-action classification (`SEND_MESSAGE`, `DELETE_CONTENT`, `PURCHASE`, `SENSITIVE_SETTINGS`).
- `AgentOrchestrator`: Drives the Observe → Plan → Validate → (Optional Blocking Confirmation) → Act → Verify → Recover loop with pause/resume and live telemetry state updates.
- `DemoScenarioEngine`: Deterministic state machine modeling a 3D game engine workflow with unexpected modal injection so every phase can be audited offline without API credentials.

### Phone Control Layer (`com.example.control`)
- `NexusAccessibilityService`: Retrieves redacted window node hierarchies and dispatches gestures (`dispatchGesture`) and `ACTION_SET_TEXT` / `GLOBAL_ACTION_BACK`.
- `ScreenCaptureService` & `ScreenCaptureStore`: Android 14+ `mediaProjection` foreground service capturing throttled JPEG frames with mandatory `MediaProjection.Callback.onStop()` cleanup.
- `AutomationForegroundService`: Android 14+ `specialUse` foreground service displaying ongoing notification status, a direct `ACTION_EMERGENCY_STOP` notification button, and an optional user-approved `TYPE_APPLICATION_OVERLAY` floating stop button.
- `AppLauncher`: Resolves installed launchable apps via `PackageManager` (`<queries>`) and standard `Intent.ACTION_MAIN` launch intents.

### Persistence (`com.example.data`)
- `NexusDatabase` / `NexusDao` / `NexusMemoryRepository`: Room persistence for chat history, tasks, task steps, action logs, learned UI patterns, and non-secret provider metadata.
- `NexusPreferencesRepository`: DataStore preferences for UI settings, Demo Mode, Memory toggle, Privacy Guardrails, and consent state.

## 3. Future Implementation Plan (v0.2+)
- Normalized `[0..1000]` screen coordinate grounding for game-engine canvas UIs.
- Multi-task queue scheduling with per-app permission profiles.
- Exportable JSON/Markdown audit logs from Action History.
