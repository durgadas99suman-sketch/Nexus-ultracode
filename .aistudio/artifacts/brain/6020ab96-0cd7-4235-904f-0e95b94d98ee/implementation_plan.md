# NEXUS ULTRA CODE — v0.1 Alpha Implementation Plan

An AI-powered Android phone operator built with Kotlin and Jetpack Compose that observes on-screen interfaces, plans multi-step workflows with structured tool calls, executes permitted native Android actions, verifies outcomes, and recovers from unexpected states—all guarded by a local, provider-independent Emergency Stop and strict user-control safeguards.

---

## User Review & Critical Decisions

> [!IMPORTANT]
> The following architectural and UX decisions were confirmed during clarification and establish the foundation for v0.1 Alpha:

- **Emergency Stop Everywhere**: A high-contrast red **EMERGENCY STOP** control will live in a persistent top command header across all app screens, in the persistent foreground notification, and as an optional floating overlay stop button when the user explicitly grants overlay permission.
- **Sensitive Action Safety Gate**: Actions classified as sending messages, deleting content, making purchases, or changing sensitive system settings will immediately pause the task queue and trigger a blocking confirmation dialog requiring explicit user approval before execution.
- **Interactive Demo Mode (No API Key Required)**: Out of the box, Demo Mode provides a simulated 3D game engine workspace scenario and a live dry-run agent execution loop so auditors and users can test the full Observe → Plan → Act → Verify → Recover → Emergency Stop pipeline without external API keys.
- **Hybrid Vision Strategy**: The Vision Engine prioritizes the live Accessibility UI tree (annotated, privacy-redacted node graph) as its primary structured signal and pairs it with optional user-approved screen capture frames for multimodal models and custom-rendered UIs (such as game engines).

> [!NOTE]
> **Self-Contained Project & Deliverables**: The resulting project is structured as a complete, standalone Android Studio / Gradle repository—complete with Gradle wrapper, custom launcher/branding assets derived from the official logo, automated unit/Robolectric tests, GitHub Actions APK build workflow, architecture docs, and honest limitation notes—ready for direct ZIP export or GitHub push.

---

## 1. Overview & Core Concept

- **What It Does**: NEXUS ULTRA CODE lets users issue natural-language goals (such as *"Create a 3D horror game using this game engine"*) and watch an autonomous yet user-governed agent inspect the active screen, reason over visible controls and unfamiliar UIs, break goals into structured steps, perform native Android interactions (tap, scroll, swipe, type, back, launch app), verify screen state changes, and recover when screens behave unexpectedly.
- **Target Audience**: Power users, Android automation builders, developers testing unfamiliar app flows, and independent technical auditors evaluating safe, transparent, BYOK (Bring Your Own Key) on-device AI agency.
- **Key Value**: Combines multi-provider BYOK flexibility (Groq, Google Gemini, OpenAI, and OpenAI-compatible endpoints) with genuine Android-native control (`AccessibilityService`, `MediaProjection`, `Intent`, and Foreground Services), strict local credential security, and zero-trust local safety overrides.

---

## 2. User Experience & Visual Design

### Visual Identity & Theme (`AI • CONTROL • CREATE`)

- **Aesthetic Direction**: Dark cyberpunk command console inspired directly by the official **NEXUS ULTRA CODE** emblem—deep obsidian black surfaces framed by razor-sharp neon purple and electric cyan-blue energy arcs, high-legibility technical telemetry, and unmistakable crimson safety overrides.
- **Color Palette & Tokens**:
  - **Backgrounds**: True OLED Obsidian (`#05060A`), Elevated Carbon (`#0D1017`), Glass Panel (`#141923`).
  - **Primary & Secondary Accents**: Neon Violet (`#A855F7` / `#9333EA`) paired with Electric Cyan (`#00E5FF` / `#38BDF8`) for active agent states, tool call badges, and glowing borders.
  - **Safety & Telemetry Semantics**: Crimson Alert (`#FF2A4B`) reserved exclusively for **EMERGENCY STOP** and critical failures; Emerald Verified (`#10B981`) for verified steps; Amber Caution (`#F59E0B`) for paused/confirmation-gated actions.
- **Typography & Hierarchy**:
  - **Display & Headers**: *Space Grotesk* (bold geometric tech authority for screen headers, status banners, and agent states).
  - **Body & Chat**: *Inter* (clean, high-contrast readability for AI reasoning and user prompts).
  - **Telemetry & Tool Calls**: *JetBrains Mono* (tabular precision for structured tool payloads, UI node bounds, coordinates, and action logs).
- **Branding Integration**: The official NEXUS ULTRA CODE logo is embedded as the custom adaptive launcher icon (foreground + background + legacy round/square mipmaps) and featured in the command header/splash identity badge.

### Application Interface & Core User Flows

A persistent **Command Header** anchors the top of every screen with the NEXUS ULTRA CODE mark, live agent state pill (`IDLE`, `OBSERVING`, `ACTING`, `PAUSED`, `E-STOPPED`), and the always-reachable red **EMERGENCY STOP** button. Bottom navigation (adapting to a navigation rail on tablets/foldables) connects the five core sections:

1. **Home / Chat**:
   - Conversational command interface with quick-start scenario chips (including the *"Create a 3D horror game using this game engine"* Demo Mode dry-run), active provider/model selector pill, streaming AI reasoning cards, structured tool-call previews, and a prominent **Stop Generation** button alongside the prompt bar.
2. **Control Center**:
   - Unified operational cockpit displaying live device connection status (Accessibility Service, Screen Capture, Overlay, Notifications), one-tap permission setup launchers, Start/Stop automation controls, interactive Demo Dry-Run canvas preview, current task telemetry, and a real-time **Action History** stream.
3. **Model Hub**:
   - Modular BYOK provider cards for **Groq**, **Google Gemini**, **OpenAI**, and **OpenAI-Compatible** custom endpoints. Supports encrypted API key entry, base URL customization, model selection, streaming toggle, and live **Test Connection** diagnostics with clear HTTP/auth error reporting.
4. **Task Manager**:
   - Live step-by-step execution board showing the active task's **Planned**, **Completed**, and **Failed** steps, verification badges, recovery attempts, and immediate **Pause / Resume / Abort** controls.
5. **Settings**:
   - Controls for neon theme intensity, Memory Engine management (inspect, toggle, or clear learned UI patterns and task history), granular Automation Permissions, Privacy Guardrails (OTP/password/payment redaction & sensitive-action confirmation rules), API Credential Wipe, Floating Stop Overlay toggle, and Demo Mode toggle.

### Interactive Feedback & Motion

- **Living Telemetry**: Subtle animated neon border pulse while the agent is actively observing or executing; crisp spring transitions (`< 300ms`) between task phases; immediate haptic/visual confirmation on Emergency Stop activation.
- **Safety Dialogs & Empty States**: Blocking high-contrast safety modal with exact action summary (target app, node label, risk category) whenever a sensitive action triggers a pause; helpful onboarding cards when permissions or API keys are not yet configured.

---

## 3. Key Product Decisions & Trade-Offs

- **Local Keystore Encryption for BYOK Credentials**:
  - *Chosen Approach*: Encrypt API keys locally using Android Keystore AES-256-GCM keys wrapped around local credential storage, keeping raw keys completely outside Room and logs.
  - *Why*: Meets strict BYOK security requirements without requiring cloud accounts or deprecated dependencies, and ensures keys never leak in backups or crash dumps.
- **Room Database for Local Memory Engine & Task History**:
  - *Chosen Approach*: Persist chat history, tasks, step outcomes, action logs, and learned interface patterns in a device-local Room database.
  - *Why*: All user data and learned app UI maps remain strictly on-device, fast, and reactive via Kotlin `Flow`, matching the privacy-first local operator model.
- **Structured Tool-Calling Protocol Over Raw Text Parsing**:
  - *Chosen Approach*: All AI providers normalize responses into a strict, sealed `AgentToolCall` schema (`tap_node`, `tap_coordinates`, `scroll`, `swipe`, `type_text`, `press_back`, `open_app`, `wait_and_observe`, `complete_task`, `request_user_help`) validated by a deterministic `ActionValidator` before execution.
  - *Why*: Prevents arbitrary or malformed model output from triggering unintended device actions, enables uniform safety-gate inspection, and works identically across Gemini, OpenAI, Groq, and Demo Mode.
- **Android 14+ Compliant Foreground Services**:
  - *Chosen Approach*: Separate `specialUse` foreground service declaration for visible automation control (with persistent notification + Emergency Stop action) and `mediaProjection` foreground service started strictly after explicit user screen-capture consent.
  - *Why*: Guarantees full compliance with Android 14/15 foreground service policies and Play integrity rules without root, ADB, or hidden background activity.

---

## 4. Technical Architecture & Data Strategy

### System Architecture Diagram

```
┌────────────────────────────────────────────────────────────────────────────┐
│                        JETPACK COMPOSE PRESENTATION                        │
│  ┌──────────────────────────────────────────────────────────────────────┐  │
│  │ Persistent Command Header (Status Pill + Red EMERGENCY STOP Button)  │  │
│  └──────────────────────────────────────────────────────────────────────┘  │
│   [Home / Chat]  [Control Center]  [Model Hub]  [Task Manager]  [Settings] │
└───────────────────────────────┬──────────────────────────┬─────────────────┘
                                │ StateFlow / Intents      │ Direct Hard Override
                                ▼                          ▼
┌──────────────────────────────────────────┐   ┌─────────────────────────────┐
│             AI AGENT ENGINE              │   │  EMERGENCY STOP CONTROLLER  │
│                                          │   │  (Local, AI-Independent)    │
│  ┌────────────┐      ┌────────────────┐  │◄──┤  • Cancels Coroutine Jobs   │
│  │   Vision   │─────►│    Planning    │  │   │  • Clears Action Queue      │
│  │   Engine   │      │     Engine     │  │   │  • Aborts HTTP/SSE Streams  │
│  └─────▲──────┘      └───────┬────────┘  │   │  • Locks Until User Reset   │
│        │                     ▼           │   │  • Notification & Overlay   │
│  ┌─────┴──────┐      ┌────────────────┐  │   └─────────────────────────────┘
│  │Verification│◄─────│     Action     │  │
│  │ & Recovery │      │  & Safety Gate │  │
│  └─────▲──────┘      └───────┬────────┘  │
│        │                     │           │
│  ┌─────┴─────────────────────┴────────┐  │
│  │     Memory Engine (Room + Flow)    │  │
│  └────────────────────────────────────┘  │
└────────┬─────────────────────┬───────────┘
         │ Structured Prompts  │ Validated Tool Calls
         ▼                     ▼
┌─────────────────────┐  ┌───────────────────────────────────────────────────┐
│  AI PROVIDER LAYER  │  │           ANDROID-NATIVE CONTROL LAYER            │
│  • Groq (SSE)       │  │  • NexusAccessibilityService (UI Tree + Gestures) │
│  • Gemini (Stream)  │  │  • ScreenCaptureService (MediaProjection + API14) │
│  • OpenAI (SSE)     │  │  • AutomationForegroundService (Stop Notification)│
│  • Custom OpenAI    │  │  • FloatingStopOverlayController (Optional)       │
│  • Demo Engine      │  │  • AppLauncher (PackageManager / Intent APIs)     │
│  [Keystore Vault]   │  │  • PrivacyRedactor (Masks Password/OTP/Payment)   │
└─────────────────────┘  └───────────────────────────────────────────────────┘
```

### Data Model & State

- **ProviderConfig & Vault**: Stores selected provider type (`GROQ`, `GEMINI`, `OPENAI`, `OPENAI_COMPATIBLE`), endpoint base URL, selected model ID, streaming flag, and masked key status; raw API keys are stored encrypted in Android Keystore-backed local preferences.
- **AgentTask & TaskStep**: Tracks active/historical tasks (`id`, `goalPrompt`, `status`, `createdAt`), ordered steps (`planned`, `in_progress`, `completed`, `failed`, `recovered`), verification notes, and retry counts.
- **ActionLogEntry**: Immutable audit trail of every observed screen summary, tool call, safety gate decision, execution latency, and success/error result.
- **LearnedUiPattern**: Memory Engine records mapping target app packages and screen signatures to previously successful navigation hints and element roles.
- **AgentRuntimeState**: Reactive `StateFlow` combining current engine phase, emergency-stop lock flag, pending sensitive-action confirmation request, live screen snapshot metadata, and active streaming assistant output.

### Interactive Component & State Mapping

- **Prompt Submission & Demo Dry-Run**: Submitting a goal in Home/Chat validates either an active configured provider key or active Demo Mode, creates an `AgentTask` in Room, and starts the Observe → Plan → Act → Verify → Recover coroutine loop inside `AgentOrchestrator`.
- **Safety Gate Interception**: Before dispatching any action, `ActionValidator` checks (1) Emergency Stop lock, (2) Privacy & Security boundaries (blocking lock screens, system permission dialogs, and credential fields), and (3) Sensitive Action classification (sending messages, deleting items, payments, sensitive settings). Triggering rule (3) pauses execution and emits a `PendingConfirmation` state that renders the blocking Compose confirmation dialog; only explicit approval resumes execution.
- **Emergency Stop Trigger**: Tapping the top-bar **EMERGENCY STOP**, notification action, or floating stop button sets an atomic `isEmergencyStopped = true` flag on the singleton `EmergencyStopController`, cancels the active agent `Job` and OkHttp `Call`s, flushes queued actions, halts Accessibility gesture dispatch, and keeps automation locked until the user manually taps **Reset Emergency Stop**.
- **Model Hub Connection Testing**: Selecting a provider and tapping **Test Connection** sends a lightweight authenticated models/completion probe via OkHttp, streaming clear diagnostic status (valid, 401 invalid key, 404 model/endpoint, timeout, offline) directly to the card UI.

### Key Sequences & Integrations

- **Multi-Provider Streaming**: Unified OkHttp SSE client supporting Server-Sent Events for OpenAI/Groq/OpenAI-compatible `chat/completions` (`stream=true`) and Gemini `streamGenerateContent?alt=sse`, allowing instant mid-stream cancellation on Stop Generation or Emergency Stop.
- **Privacy Redaction Pipeline**: Both Accessibility tree extraction and screenshot metadata pass through `PrivacyRedactor`, stripping nodes marked `isPassword`, input fields matching OTP/PIN/CVV/card patterns, and password-manager packages before any prompt leaves the device.
- **Automated Verification & CI**: Local JVM unit tests and Robolectric tests (`@Config(sdk = [36])`) cover the 6-module agent loop, structured tool validation, privacy redaction, emergency-stop isolation, provider endpoint/error handling, and Compose CUJs; `.github/workflows/build.yml` runs `./gradlew testDebugUnitTest assembleDebug` on JDK 17 and uploads the debug APK artifact.
