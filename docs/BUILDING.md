# Building FriendShield

FriendShield uses a **Gradle multi-project build** with a single pure Java 17 `:core` module and a dynamic `:mod` module configured by `versions/<mc>.properties`.

## Prerequisites

- **Temurin JDK 25** (set as `JAVA_HOME` for the Gradle daemon so Fabric Loom `1.19.7` supports both obfuscated `1.19.1–1.21.11` and unobfuscated `26.1–26.4` targets)
- **Temurin JDK 21** (for `1.20.5–1.21.11`)
- **Temurin JDK 17** (for `:core` and `1.19.1–1.20.4`)

Gradle toolchains automatically select the matching compiler JDK for each target.

## Common Tasks

### 1. Run Core Unit Tests

```powershell
.\gradlew.bat :core:test --no-daemon
```

### 2. Build a Specific Minecraft Version

```powershell
.\gradlew.bat :mod:build --no-daemon "-PtargetMc=1.21.11"
```

The final release JAR is automatically copied to:

```text
releases/mc-<version>/friendshield-<mod_version>+mc<version>.jar
```

### 3. Build All 29 Supported Releases

**Windows (PowerShell):**

```powershell
.\scripts\build-all.ps1
```

**Linux / macOS:**

```bash
./scripts/build-all.sh
```

## Notes for Windows PowerShell 5.1

- Always quote Gradle properties containing dots: `"-PtargetMc=1.21.11"`.
- Ensure `JAVA_HOME` points to JDK 25 before invoking `.\gradlew.bat`.

## CI/CD & Modrinth Publishing

GitHub Actions includes two workflows under `.github/workflows/`:

1. **`build.yml` (`Build and Test`):** Runs on every push/PR to `main`. Executes `:core:test` on JDK 17 and builds all 29 stable Minecraft releases (`1.19.1`–`26.4`), uploading each JAR as a workflow artifact.
2. **`release-modrinth.yml` (`Release and Publish to Modrinth`):** Runs on GitHub Release publish or manual **Run workflow** dispatch. It runs `:core:test`, builds all 29 JARs, publishes Maven packages (`:core` and `:mod`) to **GitHub Packages**, optionally attaches all JARs to a GitHub Release, and uploads each version directly to **Modrinth** (`https://modrinth.com/project/friendshield`) via `scripts/publish_modrinth.py`.

### Configuring Your Modrinth API Key (`MODRINTH_TOKEN`)

Never commit API tokens into source files. Instead:

1. Generate a Personal Access Token on Modrinth (**Account Settings → PATs**) with **`CREATE_VERSION`** scope.
2. On GitHub, open **`https://github.com/Syxlor/FriendShield/settings/secrets/actions`**, click **New repository secret**:
   - **Name:** `MODRINTH_TOKEN`
   - **Secret:** paste your Modrinth PAT
3. Trigger **Release and Publish to Modrinth** from the **Actions** tab (or push a tag like `v1.0.0`).

Or publish directly from your terminal using an environment variable:

```powershell
$env:MODRINTH_TOKEN = "your_modrinth_token_here"
python .\scripts\publish_modrinth.py --dry-run
python .\scripts\publish_modrinth.py
```
