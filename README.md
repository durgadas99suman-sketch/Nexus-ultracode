# NEXUS ULTRA CODE — v0.1 Alpha

**AI • CONTROL • CREATE**  
*An AI-powered Android phone operator built with Kotlin, Jetpack Compose, AccessibilityService, MediaProjection, and local Emergency Stop safeguards.*

- **Application ID / Android Package**: `com.nexusultracode.operator`
- **Minimum SDK**: Android 8.0 (API 26)
- **Target / Compile SDK**: Android 16 (API 36), tested for Android 14+ foreground service compliance
- **Version**: `0.1-alpha`

---

## Core Capabilities

1. **Modular 6-Engine Agent Architecture**
   - **Vision Engine**: Combines redacted Accessibility UI hierarchies with optional user-approved MediaProjection screenshots.
   - **Planning Engine**: Emits structured JSON tool calls (`tap_node`, `tap_coordinates`, `scroll`, `swipe`, `type_text`, `press_back`, `open_app`, `wait_and_observe`, `complete_task`, `request_user_help`).
   - **Action Engine**: Validates every action via deterministic `ActionValidator` before dispatching native Accessibility gestures or Intent launches.
   - **Verification Engine**: Observes post-action screen transitions to confirm progress.
   - **Recovery Engine**: Dismisses unexpected modals, waits for transitions, presses Back, or escalates to manual user takeover after repeated failures.
   - **Memory Engine**: Persists tasks, step outcomes, action logs, and learned interface patterns locally in Room.

2. **BYOK Multi-Provider AI System**
   - Supports **Google Gemini**, **Groq**, **OpenAI**, and **OpenAI-Compatible** endpoints.
   - SSE streaming responses, model presets + custom model IDs, live API connection testing with clear HTTP/network diagnostics.
   - API keys are encrypted locally using **Android Keystore AES-256-GCM** (`AndroidKeystoreVault`) and never hardcoded or stored in Room.

3. **Critical Local Emergency Stop & Safety Gates**
   - Always-accessible red **EMERGENCY STOP** button in the persistent top Command Header, in the ongoing Foreground Notification, and as an optional draggable Floating Stop Overlay.
   - Local and AI-independent (`EmergencyStopController`): immediately cancels coroutine jobs, aborts active OkHttp calls, clears pending confirmations, and locks automation until manually reset.
   - **Blocking Confirmation Dialog** pauses automation before sending messages, deleting content, making purchases, or changing sensitive settings.
   - **Privacy Redactor** strips password fields, OTPs, payment numbers, and protected OS screens (lock screens, permission controllers, password managers).

4. **Interactive Demo Mode (Zero API Key Required)**
   - Enabled by default for immediate testing and auditing.
   - Simulates *"Create a 3D horror game using this game engine."* end-to-end—including Vision inspection, Planning, unexpected modal Recovery, Sensitive Action Confirmation Dialog, and Emergency Stop.

---

## Application Sections

- **Home / Chat**: Conversational AI chat, quick-start scenario chips, active provider/model pill, streaming responses, Stop Generation button, and Run Automation launcher.
- **Control Center**: Automation start/stop controls, Emergency Stop trigger, live permission & service status grid, Vision snapshot summary, and real-time Action History stream.
- **Model Hub**: Provider cards (Gemini, Groq, OpenAI, OpenAI-Compatible), encrypted BYOK API key entry, endpoint & model configuration, streaming toggle, and live API connection tests.
- **Task Manager**: Active task details, Planned / Completed / Failed step breakdown, Pause / Resume / Abort controls, and local Memory Engine stats.
- **Settings**: Neon glow intensity, Demo Mode toggle, Memory Engine controls, Accessibility/Overlay permission shortcuts, Privacy Redaction & Safety Gate toggles, and API Credential Wipe.

---

## Installation & Permission Setup

1. Build and install `app-debug.apk` on a device running Android 8.0+ (API 26+).
2. To run **Demo Mode** (no permissions or API keys needed): open **Chat** and tap **"Try: Create a 3D horror game using this game engine"**.
3. To run **Live Device Automation**:
   - Open **Model Hub**, select a provider, paste your BYOK API key, and tap **Save Config** + **Test API**.
   - Open **Settings** and disable **Interactive Demo Mode**.
   - Open **Control Center** and enable **Accessibility Operator** (redirects to Android Accessibility Settings) and **Foreground Stop Notification**.
   - Optionally enable **MediaProjection Screen Vision** for screenshot-assisted multimodal models, and **Floating Stop Overlay** for an on-screen stop button over other apps.

---

## Build Instructions

### Prerequisites
- JDK 21 (Temurin or equivalent)
- Android SDK (API 36)

### Run Tests & Build Debug APK

```bash
chmod +x gradlew
./gradlew testDebugUnitTest --no-daemon
./gradlew assembleDebug --no-daemon
```

The debug APK is generated at:
`app/build/outputs/apk/debug/app-debug.apk`

### GitHub Actions CI
See `.github/workflows/build.yml`. Every push or pull request runs unit + Robolectric tests (`testDebugUnitTest`), builds `assembleDebug`, and uploads the debug APK artifact.

---

## Known Limitations (v0.1 Alpha)

1. **Custom-Rendered Game Canvases (OpenGL / Vulkan / Unity / Godot / Unreal)**:
   - Android's `AccessibilityService` only exposes standard Android `View` / Compose semantics nodes. Game engines that render menus directly inside a single `SurfaceView`/`GLSurfaceView` expose minimal Accessibility nodes.
   - *Current Mitigation*: Pair a vision-capable model (Gemini or GPT-4o) with MediaProjection screen capture and `tap_coordinates`.
   - *Next Step*: Add normalized coordinate grounding prompts + on-device OCR overlay mapping in v0.2.
2. **Coordinate-Relative Scaling Across Screen Rotations**:
   - If the device rotates mid-step between Vision observation and gesture dispatch, raw pixel coordinates may shift.
   - *Next Step*: Normalize tool-call coordinates to `[0..1000]` screen ratios and map against live display metrics at dispatch time.
3. **Android 14+ MediaProjection Consent Persistence**:
   - Android requires explicit user consent via the system MediaProjection prompt per capture session; the consent token cannot be persisted across app restarts.
4. **Local-Only Memory**:
   - Task history and learned UI patterns are stored solely on-device in Room (`nexus_ultra_code.db`) with no cloud sync.

See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for system diagrams, security boundaries, and module contracts.
