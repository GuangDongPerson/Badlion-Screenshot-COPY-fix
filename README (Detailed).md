# Badlion Screenshot COPY fix

**Badlion Screenshot COPY fix** is an independent plugin for Xelun. It fixes the Badlion Client
screenshot **COPY** action, which can otherwise stay on "Copying screenshot" and then report
`Could not copy screenshot` while leaving the system clipboard empty.

The plugin intercepts Badlion's screenshot-copy call inside the game JVM and writes the PNG directly
to the Windows clipboard. It does not launch PowerShell or another helper process, does not modify
Badlion's installed DLLs, and does not depend on Xelun's Badlion Electron headless host.

## Function

When Badlion finishes a screenshot it exposes these actions:

```text
BLC Screenshot [OPEN] [COPY] [UPLOAD] [TWEET] [DELETE]
```

Choosing **COPY** normally sends a request to Badlion's Electron host. That path can time out or fail
without placing an image on the clipboard. This plugin replaces the call at the Java call site and:

1. reads the screenshot path from Badlion's JSON argument;
2. verifies that the file exists and starts with the PNG signature;
3. decodes the image with Java ImageIO;
4. writes it to the system clipboard from inside the game process;
5. returns Badlion's expected `{"success":true}` or `{"success":false}` response immediately.

The clipboard write retries while Windows reports that the clipboard is busy, with a bounded number
of attempts so a failure cannot hang the game.

## Requirements and compatibility

- Windows 10 or Windows 11 x64.
- Badlion Client 1.8.9 running through Xelun's native plugin injection.
- Xelun Launcher 2.1.5 or newer.
- Java 8-compatible plugin bytecode.

This is a game-plugin runtime component, not a standalone desktop application. It needs to be
loaded into the Badlion game process by Xelun's injector. It is no longer bundled or seeded by
Xelun Launcher; install or update it as an ordinary third-party plugin.

Badlion class names can change between client updates. The transformer is deliberately defensive:
if no matching `copyImage` call site exists, it leaves the client unchanged and logs the result.

## Install

1. Download a release JAR and its `.sha256` file.
2. Verify the checksum if desired:

   ```powershell
   Get-FileHash .\badlion-screenshot-copy-fix-1.0.1.jar -Algorithm SHA256
   ```

3. Import the JAR through Xelun's Plugins page, or install it through a plugin-store release that
   points at this project's GitHub Release asset.
4. Enable the plugin and inject it into Badlion Client.
5. Take a screenshot, select `COPY`, and paste with `Ctrl+V` in Paint, Explorer, QQ, or another
   application that accepts images.

The plugin uses the stable plugin ID `badlion-screenshot-copy`, so importing this renamed release
updates a previously installed build instead of creating a duplicate plugin.

## Build

Java 8 or a newer JDK is required. The included Gradle wrapper downloads Gradle 9.4.0:

```powershell
.\gradlew.bat clean test assemble
```

The release artifact is written to:

```text
build/release/badlion-screenshot-copy-fix-1.0.1.jar
```

`shadeReleaseJar` relocates the bundled ASM implementation to `com.xelun.shaded.asm`. The small
`org.objectweb.asm.XelunScreenshotHook` bridge intentionally keeps its original name because
Badlion's loader allowlists that package for injected calls.

## Runtime files

The plugin writes only inside its own Xelun plugin directory:

```text
%LOCALAPPDATA%\Xelun\plugin\badlion-screenshot-copy\logs\plugin.log
```

Transform failures may write a diagnostic class dump under that plugin's `data` directory. No
screenshots, account tokens, or clipboard contents are sent over the network.

## Source layout

```text
src/main/java/com/xelun/badlioncopy/   plugin entry, transformer, clipboard and logging
src/main/java/org/objectweb/asm/       bootstrap-visible injected-call shim
src/main/resources/plugin.json         plugin descriptor
src/test/java/                         contract tests
tools/src/main/java/                   reproducible ASM relocation tool
build.gradle, settings.gradle          standalone Gradle build
gradlew, gradlew.bat, gradle/wrapper/  pinned Gradle wrapper
```

## Verify a build

```powershell
.\gradlew.bat test assemble
jar tf .\build\release\badlion-screenshot-copy-fix-1.0.1.jar
jar xf .\build\release\badlion-screenshot-copy-fix-1.0.1.jar plugin.json
Get-Content .\plugin.json
```

The descriptor must contain:

```json
{
  "id": "badlion-screenshot-copy",
  "name": "Badlion Screenshot COPY fix",
  "version": "1.0.1"
}
```

The JAR must contain `org/objectweb/asm/XelunScreenshotHook.class`,
`com/xelun/shaded/asm/ClassReader.class`, and no ordinary
`org/objectweb/asm/ClassReader.class` copy.

## License

GPL-3.0. See [LICENSE](LICENSE). Bundled and build-time third-party components are listed in
[THIRD-PARTY.md](THIRD-PARTY.md).
