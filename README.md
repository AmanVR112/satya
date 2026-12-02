# Satya

Satya is an Android app for checking factual claims while reading another app. Tap a floating button over an article or post, approve a screen capture, and Satya reads the visible text. The result breaks the text into individual claims so you can compare each assessment with its evidence and open the original source.

**Design walkthrough** · [View the Satya design in Figma](https://www.figma.com/design/UBqK7pTwKsM8lnYS8fZRnd/Untitled?node-id=0-1&p=f&t=d6hINC3F4kGqyo7h-0)

**Try the project** · [Run the backend](#run-the-backend) · [Try a claim through the API](#try-a-claim-through-the-api) · [Run the Android app](#run-the-android-app)

## How a check works

| Stage | What happens |
| --- | --- |
| Capture | Android asks for screen-sharing consent. Satya takes a snapshot and uses ML Kit on the device to extract text. The app sends the recognized text to the backend. |
| Research | The TypeScript API uses Qwen through a local Ollama instance to extract claims. It sends factual claims to Tavily to find relevant web sources. |
| Assessment | The backend compares each claim with source passages, considers their coverage and timing, and returns the assessment, explanation, and available evidence. |
| Review | The Android app shows the claim and source details and keeps the 30 most recent checks on the device. PostgreSQL stores submitted text, claims, sources, and evidence on the backend. |

An **Unverified** result can mean research ran out of time or the available evidence was insufficient. Read the excerpts and follow the source links when interpreting an assessment. For a demonstration, choose a public article you are comfortable submitting to the backend and searching via Tavily.

## Run the backend

You need Git, Node.js with npm (the build and tests have been run with Node 24), PostgreSQL, Ollama, and a Tavily API key. Android Studio is only needed for the mobile walkthrough. The examples below use PowerShell.

1. Clone the repository and enter the backend directory.

   ```powershell
   git clone https://github.com/AmanVR112/satya.git
   cd satya/backend
   ```

2. Start PostgreSQL and create a database named `satya`, for example by running `CREATE DATABASE satya;` in a PostgreSQL session. Create a file named `.env` in `backend/` with the following values. Replace `USERNAME` and `PASSWORD` with your local database credentials and use your own Tavily key. The database user needs permission to create tables in this database.

   ```dotenv
   DATABASE_URL="postgresql://USERNAME:PASSWORD@localhost:5432/satya?schema=public"
   TAVILY_API_KEY="your-tavily-api-key"
   PORT=3000
   ```

3. Start Ollama on the same machine as the backend. If the Ollama desktop service is already running, use it. Otherwise run `ollama serve` in a separate terminal. Download the model the backend requests.

   ```powershell
   ollama pull qwen3.5:4b
   ```

4. From `backend/`, install dependencies, generate the database client, apply the included migrations, and start the API. Leave this terminal running.

   ```powershell
   npm ci
   npx prisma generate
   npx prisma migrate deploy
   npm run dev
   ```

5. In a second terminal, run `(Invoke-RestMethod http://localhost:3000/).message`. Expect `Satya API is running`. This checks the HTTP server. The next example also exercises the database, model, and web search.

## Try a claim through the API

```powershell
$body = @{ text = 'The Eiffel Tower is in Paris.' } | ConvertTo-Json
$response = Invoke-RestMethod -Method Post -Uri 'http://localhost:3000/verification' -ContentType 'application/json' -Body $body
$response.data.results | ConvertTo-Json -Depth 12
```

A successful response includes a `verificationId`, the submitted `extractedText`, and a `results` array. For a researched claim, inspect `assessment.explanation` alongside `research.evidence` to see which passages and URLs informed the result. Results can vary with the sources retrieved. Text without a checkable claim can produce an empty list.

## Run the Android app

1. Open the repository's **android/** folder in Android Studio. Use the bundled Gradle JDK, install **Android SDK Platform 37** in SDK Manager, and sync the project.
2. Start an Android Studio emulator or connect a USB-debugging-enabled device running **Android 8.0 (API 26)** or newer. The emulator reaches the host backend at `http://10.0.2.2:3000/` automatically. For a USB device, authorize debugging and run `adb reverse tcp:3000 tcp:3000` from Android SDK Platform Tools.
3. Select the **app** run configuration and press **Run**. Choose **Skip for now** on the welcome screen to enter as a guest. Allow notifications if you want to open completed checks from the notification.
4. On the home screen, tap **Floating button** and grant Android's **Display over other apps** permission. Open a public article with a short factual sentence visible, tap Satya's floating button, and approve the Android capture prompt. If Android asks you to choose an app to share, select the article's app.
5. Open the completion notification or return to Satya and open the latest check from history. Select a claim, read the explanation, and open a source to compare it with the article. You can switch off the floating button in Satya when finished.

**Custom backend.** To connect a build to another host or port, set `satyaApiUrl` in your user Gradle properties file (`~/.gradle/gradle.properties`), then rebuild and reinstall. Use a URL reachable from the device and include the trailing slash, for example `satyaApiUrl=https://your-host.example/`.

**Optional Google sign-in.** The guest flow works with the default build. To enable the Google account chooser, configure Google OAuth for the Android package `com.amanvr112.satya` and its signing certificate, then set `satyaGoogleWebClientId` to the corresponding **Web client ID** in your user Gradle properties and rebuild. The app stores the selected identifier locally.

## Tests

Run the backend evidence-analysis tests from `backend/` after generating the Prisma client. These tests use mocked services and read the compiled JavaScript.

```powershell
npm run build
node --test test/batchEvidenceAnalyzer.test.cjs test/evidenceAnalyzer.test.cjs
```

From `android/`, use the included Gradle wrapper. The second command requires a connected device or running emulator. On macOS and Linux use `sh gradlew` in place of `.\gradlew.bat`.

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat connectedDebugAndroidTest
```

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| The API starts but verification fails | Check the backend terminal. Verify the PostgreSQL connection and migrations, confirm `ollama list` includes `qwen3.5:4b`, and check the Tavily key and search allowance. |
| The phone cannot reach the backend | Check the API health message on the host first. For USB, reconnect and repeat `adb reverse tcp:3000 tcp:3000`. If you changed the port, also update the app's base URL. |
| The capture returns no readable text | Try a visible paragraph in an ordinary browser tab. Protected windows can block capture, and image-only content may contain no recognizable text. |

## Source guide

| Directory | Responsibility |
| --- | --- |
| [Android client](android/app/src/main/java/com/amanvr112/satya/) | Compose screens, floating button, capture consent, OCR, Retrofit client, and local history |
| [Verification pipeline](backend/src/verification/) | Coordinates claim checks, aggregates evidence, and assigns assessments |
| [AI components](backend/src/ai/) | Ollama integration, claim extraction, and evidence analysis |
| [Research](backend/src/research/) | Tavily search and source handling |
| [Database](backend/prisma/) | PostgreSQL schema and migrations |
