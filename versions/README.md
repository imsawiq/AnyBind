# Version folders

The root `src/main` is the full Minecraft `1.21.1-1.21.8` source set. It contains both the shared mod code and the `1.21.1-1.21.8` API adapters, so opening the root project behaves like the base version.

`versions/1.21.9-1.21.11/src` contains only the adapters required by the newer input and list APIs. Its Gradle build reuses shared packages from the root `src/main` and excludes the root-only adapters.

All 26.x builds consume the same implementation from `versions/shared/26.x`; their own `src` folders hold only the files whose API boundary actually differs. The shared 26.x Gradle configuration also lives beside that source set.

Minecraft 26.1+ uses official, unobfuscated names and Java 25. Minecraft 26.2 moved screen ownership from `Minecraft` into `Minecraft.gui`; that difference is isolated in `ClientScreens`.

Minecraft 26.3 replaced GLFW with SDL: key codes are SDL scancodes, mouse buttons start at `1`, `InputConstants.isKeyDown` no longer takes a window, `Type.KEYSYM` is now `Type.KEYBOARD`, and the bundled tiny-file-dialogs library is gone. Those differences live in `versions/26.3/src` (`Modifier`, `ClientKeyState`, `NativeFileDialogs`, `ClientScreens`).

Minecraft 26.4 keeps the 26.3 input code but dropped the mouse position and partial tick from `extractRenderState` and list entry `extractContent` (they now come from `GuiGraphicsExtractor`), so `versions/26.4/src` also carries its own `AddBindEntry`, `AnyBindEntry`, `BindEditorList`, `BindEditScreen` and `ConfirmActionScreen`. It needs Loom 1.19 and Gradle 9.8.

Every 26.x build has `runClientGameTest`, which starts the client and checks that `{"keybind":"anybind.<id>"}` text shows the bind's key. The 1.21.1-1.21.8 root project has the same test.

A 26.x build declares which shared files it replaces through `version_source_overrides` in its own `gradle.properties` (comma-separated source paths); the shared Gradle script then leaves those files out of the source set.

Use:

```powershell
.\build-version.bat 1.21.1-1.21.8
.\build-version.bat 1.21.9-1.21.11
.\build-version.bat 26.1-26.1.2
.\build-version.bat 26.2
.\build-version.bat 26.3
.\build-version.bat 26.4
.\build-all.bat
```

Aliases `26.1`, `26.1.1`, and `26.1.2` all build the `26.1-26.1.2` source set.
