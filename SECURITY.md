# Security

## Boundary

Each environment is a guest browser window in its own Android process with its own WebView data directory. This is process-level separation
inside one app and one Android user. It is **not** a separate kernel, hypervisor or Android user, and it does not run other apps.
Treat guest content as untrusted.

## Controls

- Single permission: `INTERNET` (proxy test and guest browser). No location, storage, telephony, contacts, camera or microphone permissions.
- Backups disabled; cleartext traffic disabled; guest navigation is https-only.
- Environment configuration, including proxy passwords, is encrypted with AES-256-GCM using an Android Keystore key. If the vault cannot be opened the app
  does not overwrite it; the user must explicitly reset storage.
- Guests receive only their own settings and never open the vault. Guest activities are not exported.
- WebView: file and content access off, no JavaScript bridge, mixed content blocked, third-party cookies off, Safe Browsing on, file chooser/camera/microphone/native
  geolocation denied, no HTTP auth prompts except the configured proxy.
- Secrets are redacted from `toString`, never written to logcat, and absent from the in-app event log. No shell commands are executed.
- All inputs (names, device values, hosts, ports, credentials, coordinates, URLs, ids) are validated; ids are canonical UUIDs before use as paths.

## Virtual apps (full build)

- The engine module's manifest requests no permission and exports nothing; `scripts/verify_merged_manifest.py` fails the build if the merged
  manifest gains a permission other than `INTERNET` or an exported component other than the launcher.
- Removed from the engine: remote log upload, native-library injection hook, root/virtualization hiding, VPN stub registration, the
  public-storage log writer, the splash activity and the external hidden-API dependency. Daemon service and VPN mode are disabled in the
  configuration handed to the engine.
- Every launch of a virtual app runs checks (engine present, valid package name, host holds only `INTERNET`) and requires confirmation of two
  disclosures: shared device network and limited isolation.
- The single prebuilt binary (`libdobby.a`, two ABIs) is pinned by SHA-256 and verified in CI; its origin could not be verified.

## Limitations

- Guest apps and guest browsers share the app's Linux user; a renderer or WebView escape is not contained by an OS boundary.
- Proxy credentials are passed from host to guest in an explicit, non-exported launch intent.
- Proxy routing and identity values apply to the guest browser only. DNS/WebRTC leak protection is not independently verified; browser fingerprinting surface (WebView version, time zone, screen, fonts, GPU) is unchanged.
- Guest-only root, virtual SIM and hardware-identifier spoofing are not available and are not simulated.

Report security issues through the repository's GitHub security advisory feature.
- The full build targets API 28 behaviour, which has fewer platform protections than current targets. Use it on a test device.
- Virtual apps use the device network directly: no proxy, location or identity controls apply to them.
