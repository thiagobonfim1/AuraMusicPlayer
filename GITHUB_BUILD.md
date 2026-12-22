# Build APK no GitHub

O workflow está em `.github/workflows/android.yml`.

**Fluxo:** push para `main`/`master` → JDK 17 → Gradle 8.9 → Android SDK 35 → testes unitários → APK debug → artifact.

O APK fica em: GitHub → Actions → execução do workflow → Artifacts → `aura-music-debug-apk`.

Para executar manualmente: Actions → Android APK → Run workflow.

Este workflow gera APK de testes, não uma versão assinada para publicação.
