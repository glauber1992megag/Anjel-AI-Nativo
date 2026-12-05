# Anjel-AI-Nativo

Aplicativo Android nativo Anjel AI em Kotlin com chat Gemini e build APK via GitHub Actions.

## Código-fonte

O projeto Android está em [`native-prototype`](native-prototype/README.md).

## Build automático

O workflow [Build Android APK](.github/workflows/build-apk.yml) compila `app-debug.apk` em pushes e pull requests para `main`.

1. Abra a execução em **Actions**.
2. Selecione **Build Android APK**.
3. Baixe o artefato `anjel-ai-debug-apk`.

O APK é salvo no artifact como `app-debug.apk`.
