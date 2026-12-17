# Inkshelf

A local-first Android novel reader in the spirit of Mihon/Tachiyomi, built for reading (and soon listening to) long web-novel style books chapter by chapter.

## What it does

- **Library** of novels with covers, unread-chapter badges and a progress bar per novel.
- **Novel page** with the chapter list, read/unread state, per-chapter progress, multi-select (long-press) to mark read/unread or delete, add chapters, edit details, change cover.
- **Reader**: clean scrolling text, light/sepia/dark/black themes, text size, line spacing, serif/sans, immersive mode (tap to show controls), a progress bar for the chapter, previous/next chapter, and it reopens exactly where you stopped.
- **History** of recently read chapters.
- **Import**: one `.epub`, any number of `.txt`/`.md` files (one per chapter, sorted naturally), or one big file / pasted text split at its chapter headings (`# Chapter 3: Title`, `Chapter 3`, `Prologue`...). You can also share text or files into the app from other apps.
- **Listen**: tap the headphones in the reader (or long-press a paragraph) to have the chapter read aloud with the phone's text-to-speech voices. It highlights the paragraph being read, keeps going into the next chapter, runs with the screen off, and has play/pause in the notification. Speed, pitch and voice are in settings.

Everything is stored on the phone (Room database). Nothing is uploaded.

## Install

Every push to `main` builds a signed APK with GitHub Actions and publishes it under **Releases**. On your phone, open the latest release, download the `.apk`, and open it (allow "install unknown apps" for your browser the first time). Newer releases install over older ones and keep your library.

## Audio roadmap

Narration goes through `audio/SpeechEngine.kt`. `AndroidSpeechEngine` uses the phone's TTS (Google, Samsung, etc.). Neural voices can be added as another `SpeechEngine`:

- on-device models (e.g. Piper or Kokoro via sherpa-onnx), fully offline, or
- pre-generated audiobook files (e.g. from a cloud TTS) stored per chapter and played with Media3.

Next steps there: a Media3 `MediaSession` for lock-screen and headset controls, a sleep timer, and per-character voices.

## Building locally

Open the folder in Android Studio (JDK 17, Android SDK 35) and run the `app` configuration, or `./gradlew assembleDebug`.
