package com.novabuild.app.domain

import com.novabuild.app.model.BuildSettings
import com.novabuild.app.model.ProjectType

object WorkflowGenerator {

    fun generateWorkflow(
        projectName: String,
        projectType: ProjectType,
        branch: String,
        settings: BuildSettings,
        createRelease: Boolean = settings.createReleaseByDefault
    ): String {
        val safeName = projectName.trim().replace(Regex("[^A-Za-z0-9._-]"), "-").ifBlank { "App" }
        return when (projectType) {
            ProjectType.FLUTTER -> flutterWorkflow(safeName, branch, settings, createRelease)
            ProjectType.ANDROID_KOTLIN,
            ProjectType.ANDROID_JAVA,
            ProjectType.GRADLE -> androidGradleWorkflow(safeName, branch, settings, createRelease)
            ProjectType.REACT_NATIVE -> reactNativeWorkflow(safeName, branch, settings, createRelease)
            ProjectType.IONIC_CAPACITOR -> capacitorWorkflow(safeName, branch, settings, createRelease)
            ProjectType.WEB_STATIC,
            ProjectType.OTHER -> staticWebCheckWorkflow(safeName, branch)
        }
    }

    private fun StringBuilder.appendAndroidSdkSetup() {
        // ubuntu-latest runners already ship with the Android SDK. Avoid the
        // third-party setup-android action (it can fail on newer runner images)
        // and simply configure + accept licenses using the preinstalled SDK.
        appendLine("      - name: Set up Android SDK")
        appendLine("        run: |")
        appendLine("          SDK=\"${'$'}{ANDROID_HOME:-${'$'}{ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}\"")
        appendLine("          if [ ! -d \"${'$'}SDK\" ]; then echo \"Android SDK not found at ${'$'}SDK\"; exit 1; fi")
        appendLine("          echo \"ANDROID_HOME=${'$'}SDK\" >> \"${'$'}GITHUB_ENV\"")
        appendLine("          echo \"ANDROID_SDK_ROOT=${'$'}SDK\" >> \"${'$'}GITHUB_ENV\"")
        appendLine("          echo \"Using preinstalled Android SDK at ${'$'}SDK\"")
        appendLine("          ls \"${'$'}SDK\"")
        appendLine("          SDKMGR=\"${'$'}(find \"${'$'}SDK/cmdline-tools\" -path '*/bin/sdkmanager' 2>/dev/null | sort -V | tail -n 1)\"")
        appendLine("          if [ -n \"${'$'}SDKMGR\" ]; then")
        appendLine("            yes | \"${'$'}SDKMGR\" --licenses > /dev/null 2>&1 || true")
        appendLine("          fi")
        appendLine()
    }

    private fun flutterWorkflow(
        appName: String,
        branch: String,
        settings: BuildSettings,
        createRelease: Boolean
    ): String = buildString {
        appendLine("name: Nova Build - $appName (Flutter)")
        appendLine()
        appendLine("on:")
        appendLine("  push:")
        appendLine("    branches: [\"$branch\"]")
        appendLine("  workflow_dispatch:")
        appendLine()
        appendLine("permissions:")
        appendLine("  contents: write")
        appendLine()
        appendLine("jobs:")
        appendLine("  build:")
        appendLine("    runs-on: ubuntu-latest")
        appendLine("    steps:")
        appendLine("      - name: Checkout repository")
        appendLine("        uses: actions/checkout@v4")
        appendLine()
        appendLine("      - name: Set up Java ${settings.jdkVersion}")
        appendLine("        uses: actions/setup-java@v4")
        appendLine("        with:")
        appendLine("          distribution: temurin")
        appendLine("          java-version: '${settings.jdkVersion}'")
        appendLine()
        appendLine("      - name: Set up Flutter (${settings.flutterChannel})")
        appendLine("        uses: subosito/flutter-action@v2")
        appendLine("        with:")
        appendLine("          channel: '${settings.flutterChannel}'")
        appendLine("          cache: true")
        appendLine()
        appendLine("      - name: Install dependencies")
        appendLine("        run: flutter pub get")
        appendLine()
        if (settings.runFlutterTests) {
            appendLine("      - name: Run Flutter tests")
            appendLine("        run: flutter test")
            appendLine()
        }
        appendLine("      - name: Build release APK")
        appendLine("        run: flutter build apk --release")
        appendLine()
        appendLine("      - name: Prepare APK output")
        appendLine("        run: |")
        appendLine("          mkdir -p dist")
        appendLine("          cp build/app/outputs/flutter-apk/app-release.apk \"dist/$appName-v1.0.\${{ github.run_number }}.apk\"")
        appendLine("          ls -lh dist/")
        appendLine()
        appendLine("      - name: Upload APK artifact")
        appendLine("        uses: actions/upload-artifact@v4")
        appendLine("        with:")
        appendLine("          name: $appName-apk")
        appendLine("          path: dist/*.apk")
        appendLine("          if-no-files-found: error")
        appendLine("          retention-days: 30")
        if (createRelease) {
            appendLine()
            appendLine("      - name: Publish GitHub Release")
            appendLine("        uses: softprops/action-gh-release@v2")
            appendLine("        with:")
            appendLine("          tag_name: v1.0.\${{ github.run_number }}")
            appendLine("          name: $appName v1.0.\${{ github.run_number }}")
            appendLine("          make_latest: true")
            appendLine("          files: dist/*.apk")
        }
    }

    private fun androidGradleWorkflow(
        appName: String,
        branch: String,
        settings: BuildSettings,
        createRelease: Boolean
    ): String {
        val gradleTask = settings.gradleTask.ifBlank { "assembleRelease" }
        return buildString {
            appendLine("name: Nova Build - $appName (Android)")
            appendLine()
            appendLine("on:")
            appendLine("  push:")
            appendLine("    branches: [\"$branch\"]")
            appendLine("  workflow_dispatch:")
            appendLine()
            appendLine("permissions:")
            appendLine("  contents: write")
            appendLine()
            appendLine("jobs:")
            appendLine("  build:")
            appendLine("    runs-on: ubuntu-latest")
            appendLine("    steps:")
            appendLine("      - name: Checkout repository")
            appendLine("        uses: actions/checkout@v4")
            appendLine()
            appendLine("      - name: Set up Java ${settings.jdkVersion}")
            appendLine("        uses: actions/setup-java@v4")
            appendLine("        with:")
            appendLine("          distribution: temurin")
            appendLine("          java-version: '${settings.jdkVersion}'")
            appendLine()
            appendAndroidSdkSetup()
            appendLine("      - name: Set up Gradle")
            appendLine("        uses: gradle/actions/setup-gradle@v4")
            appendLine("        with:")
            appendLine("          gradle-version: '8.9'")
            appendLine()
            appendLine("      - name: Build APK with Gradle")
            appendLine("        run: |")
            appendLine("          java -version")
            appendLine("          if [ -f ./gradlew ]; then")
            appendLine("            chmod +x ./gradlew")
            appendLine("            ./gradlew --version --no-daemon > /dev/null 2>&1 || ./gradlew --version --no-daemon")
            appendLine("            ./gradlew --no-daemon --stacktrace --console=plain $gradleTask")
            appendLine("          else")
            appendLine("            gradle --version")
            appendLine("            gradle --no-daemon --stacktrace --console=plain $gradleTask")
            appendLine("          fi")
            appendLine()
            appendLine("      - name: Collect APK files")
            appendLine("        run: |")
            appendLine("          mkdir -p dist")
            appendLine("          APK_PATH=\$(find . -path '*/build/outputs/apk/*.apk' -o -path '*/build/outputs/apk/*/*.apk' | grep -v 'androidTest' | head -n 1)")
            appendLine("          if [ -z \"\$APK_PATH\" ]; then echo 'No APK found'; exit 1; fi")
            appendLine("          cp \"\$APK_PATH\" \"dist/$appName-v1.0.\${{ github.run_number }}.apk\"")
            appendLine("          ls -lh dist/")
            appendLine()
            appendLine("      - name: Upload APK artifact")
            appendLine("        uses: actions/upload-artifact@v4")
            appendLine("        with:")
            appendLine("          name: $appName-apk")
            appendLine("          path: dist/*.apk")
            appendLine("          if-no-files-found: error")
            appendLine("          retention-days: 30")
            if (createRelease) {
                appendLine()
                appendLine("      - name: Publish GitHub Release")
                appendLine("        uses: softprops/action-gh-release@v2")
                appendLine("        with:")
                appendLine("          tag_name: v1.0.\${{ github.run_number }}")
                appendLine("          name: $appName v1.0.\${{ github.run_number }}")
                appendLine("          make_latest: true")
                appendLine("          files: dist/*.apk")
            }
        }
    }

    private fun reactNativeWorkflow(
        appName: String,
        branch: String,
        settings: BuildSettings,
        createRelease: Boolean
    ): String = buildString {
        appendLine("name: Nova Build - $appName (React Native)")
        appendLine()
        appendLine("on:")
        appendLine("  push:")
        appendLine("    branches: [\"$branch\"]")
        appendLine("  workflow_dispatch:")
        appendLine()
        appendLine("permissions:")
        appendLine("  contents: write")
        appendLine()
        appendLine("jobs:")
        appendLine("  build:")
        appendLine("    runs-on: ubuntu-latest")
        appendLine("    steps:")
        appendLine("      - name: Checkout repository")
        appendLine("        uses: actions/checkout@v4")
        appendLine()
        appendLine("      - name: Set up Node.js")
        appendLine("        uses: actions/setup-node@v4")
        appendLine("        with:")
        appendLine("          node-version: '20'")
        appendLine()
        appendLine("      - name: Install npm dependencies")
        appendLine("        run: npm install --legacy-peer-deps")
        appendLine()
        appendLine("      - name: Set up Java ${settings.jdkVersion}")
        appendLine("        uses: actions/setup-java@v4")
        appendLine("        with:")
        appendLine("          distribution: temurin")
        appendLine("          java-version: '${settings.jdkVersion}'")
        appendLine()
        appendAndroidSdkSetup()
        appendLine("      - name: Build Android APK")
        appendLine("        run: |")
        appendLine("          cd android")
        appendLine("          chmod +x ./gradlew")
        appendLine("          ./gradlew --no-daemon ${settings.gradleTask}")
        appendLine()
        appendLine("      - name: Collect APK files")
        appendLine("        run: |")
        appendLine("          mkdir -p dist")
        appendLine("          APK_PATH=\$(find android -path '*/build/outputs/apk/*.apk' -o -path '*/build/outputs/apk/*/*.apk' | head -n 1)")
        appendLine("          if [ -z \"\$APK_PATH\" ]; then echo 'No APK found'; exit 1; fi")
        appendLine("          cp \"\$APK_PATH\" \"dist/$appName-v1.0.\${{ github.run_number }}.apk\"")
        appendLine()
        appendLine("      - name: Upload APK artifact")
        appendLine("        uses: actions/upload-artifact@v4")
        appendLine("        with:")
        appendLine("          name: $appName-apk")
        appendLine("          path: dist/*.apk")
        appendLine("          if-no-files-found: error")
        if (createRelease) {
            appendLine()
            appendLine("      - name: Publish GitHub Release")
            appendLine("        uses: softprops/action-gh-release@v2")
            appendLine("        with:")
            appendLine("          tag_name: v1.0.\${{ github.run_number }}")
            appendLine("          name: $appName v1.0.\${{ github.run_number }}")
            appendLine("          make_latest: true")
            appendLine("          files: dist/*.apk")
        }
    }

    private fun capacitorWorkflow(
        appName: String,
        branch: String,
        settings: BuildSettings,
        createRelease: Boolean
    ): String = buildString {
        appendLine("name: Nova Build - $appName (Capacitor)")
        appendLine()
        appendLine("on:")
        appendLine("  push:")
        appendLine("    branches: [\"$branch\"]")
        appendLine("  workflow_dispatch:")
        appendLine()
        appendLine("permissions:")
        appendLine("  contents: write")
        appendLine()
        appendLine("jobs:")
        appendLine("  build:")
        appendLine("    runs-on: ubuntu-latest")
        appendLine("    steps:")
        appendLine("      - name: Checkout repository")
        appendLine("        uses: actions/checkout@v4")
        appendLine()
        appendLine("      - name: Set up Node.js")
        appendLine("        uses: actions/setup-node@v4")
        appendLine("        with:")
        appendLine("          node-version: '20'")
        appendLine()
        appendLine("      - name: Install dependencies & build web")
        appendLine("        run: |")
        appendLine("          npm install")
        appendLine("          npm run build --if-present")
        appendLine("          npx cap sync android || true")
        appendLine()
        appendLine("      - name: Set up Java ${settings.jdkVersion}")
        appendLine("        uses: actions/setup-java@v4")
        appendLine("        with:")
        appendLine("          distribution: temurin")
        appendLine("          java-version: '${settings.jdkVersion}'")
        appendLine()
        appendAndroidSdkSetup()
        appendLine("      - name: Build Android APK")
        appendLine("        run: |")
        appendLine("          cd android")
        appendLine("          chmod +x ./gradlew")
        appendLine("          ./gradlew --no-daemon ${settings.gradleTask}")
        appendLine()
        appendLine("      - name: Collect APK files")
        appendLine("        run: |")
        appendLine("          mkdir -p dist")
        appendLine("          APK_PATH=\$(find android -path '*/build/outputs/apk/*.apk' -o -path '*/build/outputs/apk/*/*.apk' | head -n 1)")
        appendLine("          if [ -z \"\$APK_PATH\" ]; then echo 'No APK found'; exit 1; fi")
        appendLine("          cp \"\$APK_PATH\" \"dist/$appName-v1.0.\${{ github.run_number }}.apk\"")
        appendLine()
        appendLine("      - name: Upload APK artifact")
        appendLine("        uses: actions/upload-artifact@v4")
        appendLine("        with:")
        appendLine("          name: $appName-apk")
        appendLine("          path: dist/*.apk")
        appendLine("          if-no-files-found: error")
        if (createRelease) {
            appendLine()
            appendLine("      - name: Publish GitHub Release")
            appendLine("        uses: softprops/action-gh-release@v2")
            appendLine("        with:")
            appendLine("          tag_name: v1.0.\${{ github.run_number }}")
            appendLine("          name: $appName v1.0.\${{ github.run_number }}")
            appendLine("          make_latest: true")
            appendLine("          files: dist/*.apk")
        }
    }

    private fun staticWebCheckWorkflow(appName: String, branch: String): String = buildString {
        appendLine("name: Nova Build - $appName (Web Verify)")
        appendLine()
        appendLine("on:")
        appendLine("  push:")
        appendLine("    branches: [\"$branch\"]")
        appendLine("  workflow_dispatch:")
        appendLine()
        appendLine("jobs:")
        appendLine("  verify:")
        appendLine("    runs-on: ubuntu-latest")
        appendLine("    steps:")
        appendLine("      - uses: actions/checkout@v4")
        appendLine("      - name: Verify web files")
        appendLine("        run: ls -la")
    }
}
