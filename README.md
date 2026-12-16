# YAKOUB SMART ENGINE

**Professional Android Web Browser & Universal Web Automation Engine**

A Kotlin/Jetpack Compose Android browser built on Mozilla GeckoView, with an embedded WebExtension bridge for user-authored DOM automation. This repository is the first working engineering foundation—not a claim that every item in the ambitious product brief is already complete.

## Current implementation

- Real GeckoView runtime/session and in-app browser surface (Android 8+, API 26+).
- Search/address navigation, back/forward/reload, progress, page title and navigation error state.
- Built-in privileged GeckoView WebExtension. It uses Gecko's documented native-messaging path rather than the unsupported `evaluateJS` pattern.
- DOM inspection of interactive controls; CSS selector generation and XPath querying; visibility/enabled checks; dynamic wait, click/double-click, fill/type, select, focus, hover, scroll, text assertion and reload/navigation steps.
- Workflow runner with sequential steps, optional text preconditions, per-step timeouts, bounded retry/backoff, pause/resume/stop, and an in-memory execution timeline.
- Local task create/edit/duplicate/enable/disable/delete/reorder, and JSON import/export. Task data remains in app-private storage.
- Developer panels for interactive DOM elements, sanitized DOM export, actual WebExtension `webRequest` metadata, summarized page JS errors and the automation timeline.
- Temporary in-memory history containing only origins. Private mode applies GeckoView's session private-mode setting to newly opened sessions.
- AI-provider interface seam; there is deliberately no AI key, cloud dependency, or AI requirement in the current app.
- A local automation test fixture, Kotlin runner tests, JavaScript bridge tests, and GitHub Actions for APK builds/artifacts/releases.

## Start here

1. Open the repository in Android Studio (JDK 17 and Android SDK Platform 36 are required).
2. Allow Gradle to resolve the AndroidX dependencies and GeckoView from Mozilla's Maven repository.
3. Run `./gradlew testDebugUnitTest assembleDebug`.
4. Install `app/build/outputs/apk/debug/app-debug.apk` on an Android 8+ device. GeckoView is a large native browser engine; a real ARM64 phone or an x86_64 emulator is recommended.
5. Open **Browser**, visit a site you are authorized to use, then use **Tasks**, **Automation**, and **Developer mode**.

For a standalone JavaScript-only test run: `npm run test:core` (Node.js 20+). The workflow in `.github/workflows/android.yml` builds debug and unsigned release APKs, runs unit tests, and publishes APK artifacts; version tags (`v*.*.*`) also create a GitHub Release. Release signing is intentionally not configured: add signing secrets in GitHub Actions before distributing a production release.

To try the fixtures, serve `tests/fixtures/automation-lab.html` from a local HTTP server reachable by the Android device (or place it on a test host), then navigate to that HTTP(S) URL in the browser. Do not use real credentials on test pages.

## Engineering survey and decisions

Before implementing, public repository READMEs and GeckoView documentation were reviewed across browser automation, DOM/selector tooling, extensions, network observation, workflows, AI agents and Android engines. The short list and license/platform fit are recorded here so decisions are auditable:

| Project / primary license | Useful engineering idea | Android/GeckoView decision |
|---|---|---|
| [Mozilla GeckoView](https://github.com/mozilla/geckoview) · MPL-2.0 | GeckoRuntime + per-tab GeckoSession; delegates; privileged WebExtensions and native messaging | Adopted as the embedded engine. Content interaction uses the documented built-in extension/native-message bridge. |
| [Mozilla Reference Browser](https://github.com/mozilla-mobile/reference-browser) · MPL-2.0 | Reference browser composition and Android Components patterns | Consulted as a browser architecture reference; not copied or added as a dependency (the project describes itself as a technology preview). |
| [Mozilla Fenix / firefox-android](https://github.com/mozilla-mobile/firefox-android) · MPL-2.0 | Real-world GeckoView session, navigation and extension integration | Consulted for mature patterns. The public GitHub repository is archived/migrated; no application code is vendored. |
| [Playwright](https://github.com/microsoft/playwright) · Apache-2.0 | Lazy locators, actionability checks, smart waits, assertions, traces and snapshots | Behavioral inspiration only; Playwright's bundled browser/desktop automation stack is not an Android GeckoView embed. |
| [Puppeteer](https://github.com/puppeteer/puppeteer) · Apache-2.0 | DevTools Protocol automation, screenshots and structured page operations | Not integrated: it drives Chromium/Firefox through desktop DevTools/BiDi and does not control this embedded GeckoView session. |
| [Selenium](https://github.com/SeleniumHQ/selenium) · Apache-2.0 | W3C WebDriver protocol and browser-independent test concepts | Not integrated: this app is not a WebDriver server and has no remote driver endpoint. |
| [browser-use](https://github.com/browser-use/browser-use) · MIT | DOM/state → action loop; persistent sessions; optional model-planned actions | Not imported: Python/CDP-oriented runtime does not target Android GeckoView. Its optional/agentic model layer is not needed for deterministic tasks. |
| [Stagehand](https://github.com/browserbase/stagehand) · MIT | Observe/act/extract separation and deterministic actions alongside optional AI | Architecture inspiration only; its SDK is a desktop/CDP integration, not a GeckoView Android library. |
| [Skyvern](https://github.com/Skyvern-AI/skyvern) · AGPL-3.0 | Workflow recovery, verification and semantic/vision-based planning | Not integrated: server/Playwright stack and AGPL obligations are an unnecessary fit for an offline-first Android client. No CAPTCHA bypass or stealth features are adopted. |
| [Scrapy cssselect](https://github.com/scrapy/cssselect) · BSD | Selector semantics and CSS/XPath interoperability | Not integrated: the browser already implements native CSS `querySelector` and DOM XPath; a second selector engine would add weight without improving page-level support. |
| [WorkflowCore example](https://github.com/Reza1290/browser-workflow-automation-engine) · MIT | Declarative step handlers, retry policy and execution observers | Concepts are implemented in Kotlin; no TypeScript/Playwright runtime is bundled. |

The evaluated browser extensions, DevTools/network inspectors and XPath playgrounds informed separation of page events, navigation, request metadata and automation logs. Their desktop extension APIs (Chrome DevTools Protocol, debugger permission, response-body access) are not assumed to exist in GeckoView Android. No third-party application source was copied into this repository. GeckoView itself is distributed under MPL-2.0 via Mozilla's Maven artifact; consult its bundled notices when redistributing APKs.

## Privacy and safety model

- Automation executes only from a user-created or user-selected local workflow; there is no cloud task service.
- Password, payment, token, OTP and similarly marked form controls are excluded from inspection and automation. The engine never reads input values. Common email/number/token patterns in UI labels are redacted.
- Network observation is actual Gecko WebExtension `webRequest` request metadata; this build retains only host, method, resource type and time. It does **not** capture request/response headers, bodies, cookies, or query strings.
- JavaScript errors are counted as generic page errors; page-provided error text and stacks are not retained.
- DOM snapshots are explicit user actions and contain page title, origin/path and visible-interaction metadata, but no form values or page-wide text. Exported snapshots may still disclose page labels/structure: review before sharing.
- Cookies/storage use GeckoView's normal persistent profile unless Private browsing is selected. Private mode is applied to subsequently created sessions; it does not retroactively convert an already-open tab.
- No CAPTCHA solving, access-control bypass, stealth/identity masking, credential capture, or automatic form submission to protected services is implemented.

## Important current limits / next engineering milestones

This repository establishes a real browser/automation foundation, but it is not yet a production-complete general-purpose browser. In particular, the current app has one active tab/session (no tab switcher or crash restoration), ephemeral in-memory history and timeline, no screenshot capture or raw HTML viewer, and a summarized JavaScript error panel rather than a full JavaScript console. The request monitor reports request starts and basic metadata only—there are no response status/body/header/timing views. Workflow resume/checkpoint persistence, scheduling, full accessibility-tree support, cross-origin iframe/shadow-root traversal, permission prompts/download handling, automated UI/device integration tests, signing, and a configured AI provider remain future work. GeckoView may impose constraints on WebExtension APIs and cross-origin frames; validate these on target devices before promising compatibility.

## Repository map

```text
app/src/main/java/com/yakoub/smartengine/
  ai/            AI provider interface
  automation/    step/task model and coroutine runner
  browser/       GeckoView boundary, native extension messaging, network metadata
  tasks/         local JSON task repository
  ui/            Compose dashboard, browser, tasks, runner and developer tools
app/src/main/assets/automation/  built-in GeckoView WebExtension
app/src/test/                    Kotlin unit tests
 tests/fixtures/                 local HTML interaction laboratory
 tests/*.test.cjs                Node test suite for privacy and selector helpers
.github/workflows/               Android APK CI and artifacts
```

## License

The application source in this repository is MIT licensed. GeckoView and other dependencies retain their respective licenses; they are not relicensed by this project.
