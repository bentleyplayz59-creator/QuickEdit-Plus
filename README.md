# QuickEdit Plus

A lightweight native Android text and configuration editor.

## Features
- Create, open, edit and save text-based files.
- JSON validation and pretty formatting.
- Open files from Android file managers through Android VIEW/EDIT intents.
- Uses Android's Storage Access Framework for user-granted file access.
- Pillow-generated launcher icon.
- GitHub Actions builds a debug APK and uploads it as an artifact.

## Supported formats
TXT, JSON, XML, HTML, CSS, JavaScript, Markdown, YAML, INI, and other UTF-8 text files. Unknown extensions are treated as plain text.

## Build
The GitHub Actions workflow installs Java, Android SDK, Gradle and Pillow, generates launcher icons, and runs assembleDebug. The APK is published as the QuickEdit-Plus-debug workflow artifact.

## Storage note
Android restricts access to protected app-data directories. QuickEdit Plus opens documents selected by the user or shared by another app; access depends on URI permissions granted by Android and the source file manager.
