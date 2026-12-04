# Multi-engine feasibility lab

Two separate ARM64-only debug APKs. They have separate application IDs and do not overwrite WebToApp, change the existing exported app, or share browser cookies. Neither engine is registered in the main app yet.

- WPE: Igalia WPE Android 0.3.3 / WebKit 2.50.6 from Maven Central; pinned tag uses WPEView, not the newer preview WebView API. See https://github.com/Igalia/wpe-android/tree/v0.3.3
- Cefrium: 0.23.0 libre SDK, using the public Surface API; toolchain JDK 25 / Gradle 9.7.1 / AGP 9.4 / compileSdk 37. See https://cefrium.com/quickstart/ and https://cefrium.com/docs/com/cefrium/CefriumBrowser.html
- Build each directory as an independent Gradle project: `gradle -p wpe assembleDebug` or `gradle -p cefrium assembleDebug` with the corresponding toolchain.
- The local test page opens without fetching external resources. Enter the running SillyTavern URL (default http://127.0.0.1:8000) to test actual local chat. The test fixture reports JavaScript rAF intervals, not compositor FPS. The URL field only accepts HTTPS or loopback HTTP, but this is not a network sandbox for arbitrary page subresources.
- Test on a physical phone: startup, input/IME, click, text selection, scrolling, iframes, 85% vs 100% CSS zoom, stream rendering, background/resume, cookies and memory. Stable WPE 0.3.3 has known limitations; evaluate security currency before using real data. Test with non-sensitive chat first.
- Before integrating into the main app, implement each BrowserEngine adapter and capability routing in EngineManager/EngineViewFactory/BrowserSurface, settings, export packaging, lifecycle, permission prompts, downloads, and storage separation. Cefrium requires a separate toolchain migration and compatible build/release process. Do not bypass TLS verification or load arbitrary native libraries. Keep the original System WebView/Gecko modes usable.
