# Hanjul54
- Native Kotlin / Jetpack Compose 1.7.6, Android 26+, Gradle 8.10.2. Keep the Studio application id and signing compatibility for updates. 0.4.0 installs alongside old package; see docs/learning.md. Release R8 + resource shrinking.
- 96 offline lessons and 77 warmups. Existing work IDs and courseVersion mapping must remain compatible.
- Russian instructions, Korean practice. Orange palette, quiet writing studio. No mandatory AI or mandatory progression through all lessons.
- User brings own Gemini key. Never commit, log, export, or embed credentials; only explicit requests send selected text. Network outside main thread. Treat model output as untrusted, validate structured results. Mark AI scores as estimates; no mastery claims without independent evidence.
- Read docs/learning.md for the active learning feature, then relevant source and tests. Keep UI state granular; avoid heavy dependencies. Local build from workspace: source env.sh; gradle --offline -PlocalTest -PsdkJars=$ROOT/buildenv/robo assembleRelease testDebugUnitTest.
