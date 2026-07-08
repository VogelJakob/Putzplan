# Putzplan

Wiederkehrende Aufgaben im Blick behalten – mit Ampel-Logik: Jede Aufgabe wird
nach einstellbaren Tagen erst **gelb**, dann **rot**, bis sie wieder als
erledigt markiert wird.

Ein Codebestand, zwei Verpackungen:

- **Website** (`index.html`): läuft direkt über GitHub Pages.
- **Android-App** (`android/`): dieselbe `index.html` in einer nativen App,
  plus **Homescreen-Widget**, das den Gesamtstatus zeigt („3 gelb · 1 rot“).

Funktionen: mehrere Pläne (anlegen, umbenennen, löschen), frei benennbare
Bereiche pro Plan, Aufgaben hinzufügen/löschen, Gelb-/Rot-Schwellen pro
Aufgabe, „Zufällige Aufgabe“, Cloud-Sync über alle Geräte.

---

## 1. Firebase einrichten (einmalig, ~10 Minuten, kostenlos)

Login und Sync laufen über ein eigenes Firebase-Projekt:

1. Auf <https://console.firebase.google.com> ein neues Projekt anlegen.
2. Im Projekt „Web-App hinzufügen“ (`</>`-Icon) → Nickname vergeben →
   registrieren. Das angezeigte `firebaseConfig`-Objekt in `index.html`
   bei `FIREBASE_CONFIG` eintragen (die Platzhalter `DEIN_API_KEY` usw. ersetzen).
3. Links im Menü: **Build → Authentication → Get started** → Sign-in method →
   **E-Mail/Passwort** aktivieren.
4. **Build → Firestore Database → Create database** (Produktionsmodus).
5. Bei Firestore im Tab **Regeln** einfügen und veröffentlichen:

   ```
   rules_version = '2';
   service cloud.firestore {
     match /databases/{database}/documents {
       match /putzplan/{userId} {
         allow read, write: if request.auth != null && request.auth.uid == userId;
       }
     }
   }
   ```

Danach in der Web-App oder App einmal **Registrieren** – jedes weitere Gerät
loggt sich mit denselben Daten ein.

**Datenformat-Hinweis:** Seit der Multi-Plan-Version liegt in Firestore
`{ plans: [...] }` statt `{ tasks: [...] }`. Alte Daten werden beim ersten
Laden automatisch in einen Plan „Wohnung“ migriert. Wichtig: nach dem Deploy
der neuen Version alle offenen Browser-Tabs/Geräte einmal neu laden – ein
noch offenes altes Tab würde sonst wieder das alte Format speichern.

## 2. Website deployen

`index.html` liegt im Repo-Root. In den Repo-Einstellungen unter **Pages**
die Quelle auf den Branch mit der `index.html` setzen → fertig
(`https://DEINNAME.github.io/DEINREPO/`).

## 3. Android-App bauen

Die App bündelt die `index.html` beim Build automatisch als Asset – Änderungen
an der Web-App landen also beim nächsten Build auch in der App.

**Ohne eigene Toolchain:** Bei jedem Push baut GitHub Actions
(`.github/workflows/android.yml`) eine Debug-APK. Unter
**Actions → letzter Lauf → Artifacts → `putzplan-debug-apk`** herunterladen
und auf dem Handy installieren (Installation aus unbekannten Quellen erlauben).

**Lokal:** Android Studio oder Android SDK + JDK 17, dann:

```
cd android
./gradlew assembleDebug     # → app/build/outputs/apk/debug/app-debug.apk
```

## 4. Widget

Das Homescreen-Widget zeigt einen Ampelpunkt und die Anzahl gelber/roter
Aufgaben **über alle Pläne**. Tippen öffnet die App.

- Es berechnet die Farben stündlich selbst neu, wird also auch ohne
  App-Öffnen mit der Zeit gelb/rot.
- **Einschränkung:** Änderungen, die auf *anderen* Geräten gemacht wurden
  (z. B. am PC etwas abgehakt), sieht das Widget erst, wenn die App auf dem
  Handy das nächste Mal geöffnet wird.

## 5. Im Google Play Store veröffentlichen

1. **Developer-Konto** anlegen: <https://play.google.com/console>
   (einmalig 25 USD). Hinweis: Neue private Konten müssen vor der
   Veröffentlichung einen **geschlossenen Test mit mindestens 12 Testern über
   14 Tage** durchführen – das ist die größte Hürde und Google-Vorgabe.
2. **Upload-Keystore erzeugen** (einmalig, Datei gut aufbewahren!):

   ```
   keytool -genkeypair -v -keystore release.keystore -alias putzplan \
     -keyalg RSA -keysize 2048 -validity 10000
   ```

3. **GitHub-Secrets** setzen (Repo → Settings → Secrets and variables →
   Actions): `KEYSTORE_BASE64` (Inhalt von `base64 -w0 release.keystore`),
   `KEYSTORE_PASSWORD`, `KEY_ALIAS` (z. B. `putzplan`), `KEY_PASSWORD`.
   Danach baut jeder CI-Lauf zusätzlich das signierte
   `putzplan-release-aab`-Artefakt für den Play-Upload.
4. In der Play Console App anlegen und das AAB hochladen. Pflichtangaben:
   Store-Eintrag (Screenshots, Icon 512 px, Beschreibung), **URL einer
   Datenschutzerklärung** und das **Data-Safety-Formular** (die App erhebt
   die E-Mail-Adresse für den Login via Firebase Authentication).
5. Für jedes Update in `android/app/build.gradle.kts` den `versionCode`
   erhöhen, sonst lehnt Play den Upload ab.
6. Die Application-ID (`io.github.vogeljakob.putzplan`) ist nach dem ersten
   Upload dauerhaft fixiert.
