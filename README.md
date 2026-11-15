# Tuition Tracker (Android)

Track tuition students, classes per cycle, weekly routine, salary due/paid and monthly income.
Works fully offline. Class reminders. Backup to your Google account plus export/restore files.

---

## Get the APK: build it free on GitHub (no software needed)

1. Sign in at **github.com** (create a free account if needed).
2. Top right **+** → **New repository**. Name it `TuitionTracker`, choose **Private**, click **Create repository**.
3. On the new repo page click **uploading an existing file**.
4. Unzip `TuitionTracker.zip` on your computer, open the `TuitionTracker` folder, select **everything inside it** and drag it into the GitHub page. Click **Commit changes**.
5. Check that a `.github` folder now appears in the repo file list.
   If it doesn't (some computers hide folders starting with a dot):
   **Add file → Create new file**, type the name `.github/workflows/build-apk.yml`,
   paste the contents of that file from the zip, then **Commit changes**.
6. Open the **Actions** tab. A "Build APK" run starts by itself and takes about 3–5 minutes.
   (If it asks you to enable workflows, click the green button, then **Run workflow**.)
7. When it shows a green tick, go to the repo's main page → **Releases** (right side) →
   download **TuitionTracker.apk**. You can open this page on your phone and download it directly.

If the run shows a red ✗, open it, copy the error text and send it to Claude.

## Or build with Android Studio

Install Android Studio → **Open** the `TuitionTracker` folder → wait for sync →
**Build → Build App Bundle(s) / APK(s) → Build APK(s)**.
The APK is at `app/build/outputs/apk/`.

## Install on your phone

Open the downloaded `TuitionTracker.apk`. If Android asks, allow
"Install unknown apps" for your browser/file manager, then tap **Install**.
Future versions install over the old one and keep your data.

## Backup

- **Automatic Google backup:** turn on *Settings → Google → Backup → Backup by Google One*
  on your phone. Android then saves the app's data to your Google account about once a day
  (when on Wi-Fi and charging) and restores it when you reinstall the app or set up a new phone.
- **Export backup file** (in the app's Settings): saves a `.json` file. Choose **Drive** in the
  save screen to keep it in Google Drive. **Restore from backup file** brings it back.
  Do an export now and then for extra safety, since automatic backup timing is up to Android.

## Important files

- `app/tuition.keystore` is the app's signing key. Keep it: every new version must be signed
  with the same key to install over the old one. Keep the GitHub repo **private**.
- `app/src/main/assets/index.html` contains the screens and logic.
- `app/src/main/java/com/tutor/tracker/` contains the Android part (storage, reminders, backup files).
