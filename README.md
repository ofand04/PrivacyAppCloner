# Virtual Android

A privacy-focused sandbox for Android, inspired by the compartment model of Qubes OS. You create separate
**environments**; each one is a guest browser window with its own identity, network policy and virtual location,
running in its own process with its own cookies and site data. The **full build** can also run other apps inside a
virtual space (see *Virtual apps*).

Repository: https://github.com/ofand04/AndroidAppsSandboxing — author: ofand04. Licensed under MIT; the `engine/` module is under Apache-2.0 (see `engine/NOTICE.md`).

> **Scope.** This is an ordinary Android app. It does not provide kernel-level isolation, a hypervisor,
> root, a virtual SIM, or hardware-identifier spoofing. Everything below says exactly what is and is not done.

## Architecture

| Layer | Package | Role |
|---|---|---|
| Model | `model` | Environment record, validation, network planning, identity report. Pure Kotlin, unit-tested. |
| Storage | `data` | AES-256-GCM vault (Android Keystore key). Proxy passwords live only here. |
| Runtime | `runtime` | Per-environment directories, slot assignment, heartbeat records, lifecycle/crash recovery, stop/kill, data wipe. |
| Guest | `guest` | `GuestActivity0..3`: one non-exported activity and one Android process (`:guestN`) per slot. A hardened WebView applies the environment's settings. |
| Network | `net` | `ProxyTester`: real SOCKS5 / HTTP CONNECT handshake with optional credentials. |
| Engine | `engine`, `reflection`, `reflection-compiler` | App virtualization (full build only): installs apps into a private space and runs them in stub processes by hooking Android's activity, package and service managers. Native hooks are built with the NDK. |
| Apps | `apps` | `AppsBackend` interface, launch checks, and the Apps screen. The lite build has a stub backend; the full build has the engine-backed one. |
| UI | `ui` | Jetpack Compose dashboard (Dashboard, Identity, Network, Region, Security), light/dark theme, rail or bottom navigation by screen width. |

Host and guest communicate in one direction only: the host passes a guest its own settings in the launch intent
(the guest never opens the vault); the guest writes a heartbeat file (`environments/<id>/session.rec`) that the host
reads to show status, crash recovery and resource information.

## Implemented features

- **Environment management**: create, start, stop, restart, delete; persistent encrypted configuration; per-environment
  directory and WebView data directory (`app_webview_env_<id>`); deletion wipes both. Up to 4 running at once.
- **Lifecycle safety and crash recovery**: a guest that dies without a clean stop is detected by its missing heartbeat and
  recovered to a stopped state with an error shown on its card. Stop is graceful first, then a verified force-stop of that
  guest process only.
- **Status and resources**: live state, uptime, guest process memory (PSS), data size on disk, and the verified network route.
- **Identity**: model, Android release and language are applied to the guest browser (User-Agent, `Accept-Language`,
  `navigator.language`). The *What the guest sees* table labels every value Virtual, Genuine (host) or Unavailable.
  Invalid values fall back to fixed generic constants, never to host values; if a User-Agent cannot be built the guest refuses to browse.
- **Network policy**: Proxy only / Direct / Blocked, with no silent fallback. Proxy only blocks all loading unless a valid proxy
  is applied. "Test connection" performs a real handshake. The route shown as *verified* is set only after WebView confirms the
  proxy override is active.
- **Virtual GPS**: fixed latitude/longitude (typed, tapped on an offline world map, or a city preset), Denied, or Unavailable.
  Answered inside the guest browser's geolocation API only.
- **Privacy checks before every start**: the app refuses to start an environment until its checks pass. It verifies encrypted storage,
  that the app holds no permission other than INTERNET, that the network policy can be met (a Proxy-only environment runs a live proxy
  tunnel test first and is blocked if it fails), that Direct mode was explicitly acknowledged, and that location, time zone and display
  values are valid. Warnings (for example Direct mode, or a virtual location without a matching time zone) need an explicit confirmation.
- **Virtual time zone**: an IANA zone is applied to the guest page's date and time APIs (getters, `toString`, `toLocale*`, `Intl.DateTimeFormat`).
  The device clock and UTC time are never changed. Setters, the multi-argument `Date` constructor and offset-less date strings still use the
  device zone. The script is tested in Node against daylight-saving and half-hour zones (`scripts/test_guest_scripts.js`).
- **Resizable app and adjustable text**: all windows are resizable (split-screen, freeform) and follow the system font and display size. The
  Dashboard has Text size and Interface size sliders (80-160%). Each environment has its own guest text size (50-200%) and window width preset.
- **Security dashboard**: isolation statement, actual requested permissions, feature availability matrix, in-memory security event log.

## Virtual apps (full build)

- Add an installed app (listed without the broad package-visibility permission) or an APK file picked through the system file picker.
  Apps run in virtual user 0 with their own data; remove or clear data at any time. Stop, open and remove are available per app.
- **Launch checks before every open:** the engine must be present, the package name must be valid, and the app must hold only
  `INTERNET` (otherwise the launch is blocked, because guest apps could use any permission the host holds). Two warnings need your
  confirmation each time: guest apps use the device's normal network and show your real IP, and they are separated by app data folders,
  not by the operating system.
- **Hardening applied to the engine:** the merged manifest requests no permission other than `INTERNET`; no component is exported
  (CI checks the merged manifest); the remote log uploader, native-library injection hook, root/virtualization hiding code, VPN stub
  registration, public-storage log writer and splash screen are removed; file sharing is limited to one sub-folder; the daemon service
  and VPN mode are off; `FLAG_SECURE` is respected; the hidden-API helper is local code instead of an external dependency.
- **Not available to guest apps:** a per-app proxy, virtual GPS, or the identity/time-zone settings (those apply to guest browsers only).
  With no location, camera, microphone, contacts, SMS or storage permission held by the host, guests cannot use them.
- **Cost of the engine:** it works only with the platform behaviour of Android 9, so the full build targets API 28. It uses hidden
  Android APIs and native hooks, so it may not work on every Android version or device; it has not been run on a device yet. Use it on a
  test device. Apps that check for virtualization, integrity or device attestation may refuse to run.

## Features with limitations

- **Proxy routing** covers the guest browser's WebView traffic only (Android WebView proxy override). It is not a VPN and cannot
  route other apps. HTTP proxies support credentials; **SOCKS5 with credentials is blocked** because WebView cannot authenticate to
  SOCKS5. DNS/WebRTC leaks are not independently verified (WebRTC permissions are denied). Requires a WebView with proxy-override support; otherwise traffic is blocked, not leaked.
- **Virtual GPS** needs WebView document-start script support; otherwise the guest sees location as denied. Time zone is not changed.
- **Identity** is limited to what a web page can observe. WebView version, time zone, screen, fonts and GPU remain the host's and can fingerprint the device.
- **Settings changes** apply the next time an environment starts.

## Not implemented (and why)

- **Guest-only root**: guests are web pages; nothing in them can hold root. The app never uses or requests host root and never runs shell commands.
- **Virtual SIM**: investigated. An app cannot expose a SIM to other code, register on a carrier network or provide cellular connectivity, and no guest API would consume a SIM record, so no control is offered.
- **IMEI/IMSI/serial/Android ID/hardware attestation spoofing**: impossible for an ordinary app; not attempted.

## Security model

Every guest is treated as untrusted web content. Guarantees: separate process and WebView storage per environment; guests get only their own
settings and never open the vault; non-exported guest components; https-only navigation; file chooser, camera, microphone and native location denied;
no JavaScript bridge; no mixed content; third-party cookies off; Safe Browsing on; encrypted configuration; password redaction in all `toString`s;
validated inputs; ids are strict UUIDs before use in paths; no logcat logging; no shell execution; `INTERNET` is the only permission.

**Limit:** all guests and the host share one Linux user and one app sandbox. This is process-level separation, not an equivalent of a separate kernel or hypervisor,
and a guest that escapes the WebView renderer would not be stopped by an OS boundary from this app's data. Proxy passwords travel from host to guest in a non-exported
explicit launch intent. See [SECURITY.md](SECURITY.md).

## Android compatibility

| Item | Value | Notes |
|---|---|---|
| minSdk | 28 | Per-environment WebView data directories (`WebView.setDataDirectorySuffix`) need API 28 (raised from 26 for this reason). |
| targetSdk / compileSdk | 36 / 37 | AGP 9.4 supports API 37. |
| AGP / Gradle | 9.4.0 / 9.6.0 | AGP 9.4 requires Gradle 9.6.0 or newer and JDK 17. |
| Kotlin / Compose BOM | 2.4.10 / 2026.09.00 | Kept from the original project; versions were not changed. |
| Build tools / JDK | 36.0.0 / 17 | |
| Full build | targetSdk 28, NDK 29.0.13846066, engine compileSdk 35 | The engine needs Android 9 platform behaviour; the lite build still targets API 36. |
| Added dependency | `androidx.webkit:webkit:1.14.0` | Proxy override and document-start scripts. |

## Build

Requirements: JDK 17, Android SDK platform 37 and build-tools 36.0.0, Gradle 9.6.0+.

```sh
gradle :app:testLiteDebugUnitTest :app:lintLiteDebug :app:assembleLiteDebug
# APK: app/build/outputs/apk/lite/debug/app-lite-debug.apk
gradle :app:assembleFullDebug   # needs the NDK; APK: app/build/outputs/apk/full/debug/
```

No Gradle wrapper is committed. Create it once with
`gradle wrapper --gradle-version 9.6.0` and commit `gradlew`, `gradlew.bat` and `gradle/wrapper/`.

## Build variants

| Variant | Contents | Task |
|---|---|---|
| `lite` | Guest browsers only | `gradle :app:assembleLiteDebug` |
| `full` | Guest browsers + app virtualization engine | `gradle :app:assembleFullDebug` (needs the NDK) |

## GitHub Actions

`.github/workflows/android.yml` has two jobs and runs on pushes to `main`, pull requests and manual dispatch.
`lite`: JDK 17 → Android SDK → Gradle 9.6.0 → `scripts/verify_baseline.py` → `scripts/verify_engine.py` → guest script tests (Node) → Gradle config
validation → unit tests → lint → `assembleLiteDebug` → APK check and SHA-256 → upload. `full`: SDK + NDK → engine structure check → `assembleFullDebug` →
merged-manifest check (only `INTERNET`, nothing exported) → APK check and SHA-256 → upload. Any failing step fails its job. The two jobs are independent,
so the lite build stays usable if the engine build needs work.

## Install

Download the `virtual-android-debug-apk` artifact from a workflow run, unzip, verify `SHA256SUMS.txt`, and install `app-debug.apk`
(allow installs from your file manager or `adb install`). The lite debug build installs as `com.ofand04.virtualandroid.debug`; the full debug build as `com.ofand04.virtualandroid.full.debug`.

## Known limitations

- The first CI run is the first full build of this version; the engine modules in particular have never been compiled in this configuration (Gradle 9.6 / AGP 9.4, renamed packages), so expect to fix build errors in the `full` job.
- Virtual apps have not been run on a device. Their behaviour on Android 14 and later is unknown.
- Not tested on a physical device. WebView proxy and document-start features depend on the installed WebView version.
- Closing a guest window stops that environment. Guests are not kept alive across a swipe-away by design.
- IPv6 literal proxy hosts are not supported. Hosts are validated as DNS names or IPv4.
