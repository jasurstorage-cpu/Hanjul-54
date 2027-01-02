# Hanjul54
- Read ROADMAP.md before starting a new version. Update it alongside docs/learning.md when scope or release status changes.
- Native Kotlin / Jetpack Compose 1.7.6, Android 26+, Gradle 8.10.2. Keep the Studio application id and signing compatibility for updates. 0.4.0 installs alongside old package; see docs/learning.md. Release R8 + resource shrinking.
- 96 offline lessons and 77 warmups. Existing work IDs and courseVersion mapping must remain compatible.
- Russian instructions, Korean practice. Paper, cream and warm charcoal, see docs/learning.md 0.14.0. No mandatory AI or mandatory progression through all lessons.
- User brings own Gemini key. Never commit, log, export, or embed credentials; only explicit requests send selected text. Network outside main thread. Treat model output as untrusted, validate structured results. Mark AI scores as estimates; no mastery claims without independent evidence.
- Read docs/learning.md for the active learning feature, then relevant source and tests. Keep UI state granular; avoid heavy dependencies. Build with the checked-in Gradle wrapper. See README for the optional parallel test installation.

- Default user delivery since 0.14.2 is Hanjul54 Start. Build with -PparallelInstall. Restore Hanjul54-Start.keystore from the user's private Library if missing, outside the project with mode 0600. Never generate a replacement, share it or include it in source/APK. Increment versionCode and run verify-update.sh against the previous Start APK. Stop on mismatch.

- For every requested Hanjul54 release, sync the complete project and signed APK to jasurstorage-cpu/Hanjul-54 main as requested by the owner. Verify the remote commit and tree before reporting success. Never publish keys, private configuration or user data. Preserve unrelated remote changes.
