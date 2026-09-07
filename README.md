# Turnus

Wiederkehrende Aufgaben im Blick behalten – mit Ampel-Logik: Jede Aufgabe wird
nach einstellbaren Tagen erst **gelb**, dann **rot**, bis sie wieder als
erledigt markiert wird. Keine Termine, keine Fälligkeitsdaten – nur „wie lange
ist es her“.

Eine native Android-App (Kotlin + Jetpack Compose), die **vollständig lokal**
arbeitet: alle Daten liegen in einer Room-Datenbank auf dem Gerät, die App
braucht kein Konto und kein Netz.

Funktionen: mehrere Pläne (anlegen, umbenennen, löschen), frei benennbare
Bereiche pro Plan, Aufgaben hinzufügen/löschen, Gelb-/Rot-Schwellen pro
Aufgabe, „Zufällige Aufgabe“ und ein **Homescreen-Widget** mit dem
Gesamtstatus („3 gelb · 1 rot“).

---

## 1. Ampel-Logik

Jede Aufgabe hat zwei Schwellen in Tagen und den Zeitpunkt der letzten
Erledigung. Daraus wird der Status live berechnet:

| Tage seit Erledigung | Status |
| --- | --- |
| kleiner als `yellowDays` | grün |
| ab `yellowDays` | gelb |
| ab `redDays` | rot |

Definiert ist das an genau einer Stelle – `domain/Status.kt`. App-Liste und
Widget rechnen beide darüber, damit sie nicht auseinanderlaufen können.

Beim allerersten Start legt die App einen Plan „Wohnung“ mit vier Bereichen
(Küche, Bad, Flur, Zimmer) und 30 Aufgaben an. Danach ist alles frei
editierbar.

## 2. App bauen

**Ohne eigene Toolchain:** Bei jedem Push baut GitHub Actions
(`.github/workflows/android.yml`) eine Debug-APK. Unter
**Actions → letzter Lauf → Artifacts → `turnus-debug-apk`** herunterladen und
auf dem Handy installieren (Installation aus unbekannten Quellen erlauben).

**Lokal:** Android Studio oder Android SDK + JDK 17, dann:

```
cd android
./gradlew assembleDebug     # → app/build/outputs/apk/debug/app-debug.apk
```

## 3. Widget

Das Homescreen-Widget zeigt einen Ampelpunkt und die Anzahl gelber/roter
Aufgaben **über alle Pläne**. Tippen öffnet die App.

- Es liest dieselbe Room-Datenbank wie die App, ist also sofort nach dem
  Abhaken aktuell – ein App-Neustart ist nicht nötig.
- Zusätzlich rechnet es stündlich neu (WorkManager), damit die Ampel auch
  ohne Zutun mit der Zeit auf gelb und rot springt.

## 4. Im Google Play Store veröffentlichen

1. **Developer-Konto** anlegen: <https://play.google.com/console>
   (einmalig 25 USD). Hinweis: Neue private Konten müssen vor der
   Veröffentlichung einen **geschlossenen Test mit mindestens 12 Testern über
   14 Tage** durchführen – das ist die größte Hürde und Google-Vorgabe.
2. **Upload-Keystore erzeugen** (einmalig, Datei gut aufbewahren!):

   ```
   keytool -genkeypair -v -keystore release.keystore -alias turnus \
     -keyalg RSA -keysize 2048 -validity 10000
   ```

3. **GitHub-Secrets** setzen (Repo → Settings → Secrets and variables →
   Actions): `KEYSTORE_BASE64` (Inhalt von `base64 -w0 release.keystore`),
   `KEYSTORE_PASSWORD`, `KEY_ALIAS` (z. B. `turnus`), `KEY_PASSWORD`.
   Danach baut jeder CI-Lauf zusätzlich das signierte
   `turnus-release-aab`-Artefakt für den Play-Upload.
4. In der Play Console App anlegen und das AAB hochladen. Pflichtangaben:
   Store-Eintrag (Screenshots, Icon 512 px, Beschreibung), **URL einer
   Datenschutzerklärung** und das **Data-Safety-Formular**. Letzteres ist
   kurz: die App erhebt keine Daten und sendet nichts an Server.
5. Für jedes Update in `android/app/build.gradle.kts` den `versionCode`
   erhöhen, sonst lehnt Play den Upload ab.
6. Die Application-ID (`io.github.vogeljakob.turnus`) ist nach dem ersten
   Upload **dauerhaft fixiert** und lässt sich danach nicht mehr ändern.

## 5. Aufbau

```
android/app/src/main/java/io/github/vogeljakob/turnus/
  MainActivity.kt        Einstieg, setzt das Compose-UI auf
  domain/Status.kt       Ampel-Logik (die einzige Definition)
  data/                  Room: Pläne, Bereiche, Aufgaben, DAO, Datenbank
  seed/Defaults.kt       Startplan für den ersten App-Start
  ui/                    Compose-Oberfläche, ViewModel, Theme, Dialoge
  widget/                Homescreen-Widget + stündlicher WorkManager-Job
```

## 6. Roadmap

- **Standardaufgaben & Gambling** – geplant, siehe
  [`docs/plan-standardaufgaben-und-gambling.md`](docs/plan-standardaufgaben-und-gambling.md):
  ein wiederverwendbarer Vorlagen-Katalog (statt des einmaligen Startplans) und
  eine gewichtete Ziehung, die aus dem Intervall einer Aufgabe eine
  Wahrscheinlichkeit macht.
- **To-Do-Liste** – die Ziehung soll später mehrere Aufgaben auf einmal ziehen
  können; diese Menge ist dann die Tagesliste. Dazu kämen einmalige Aufgaben
  ohne Turnus, die beim Abhaken verschwinden, statt ihr Intervall neu zu
  starten. Bewusst nach der Ziehung eingeplant, weil sie darauf aufbaut.
- **Cloud-Sync / mehrere Geräte** – bewusst zurückgestellt. Eine frühere
  Version lief komplett über Firebase Authentication + Firestore; dieser Stand
  liegt unverändert im Branch
  [`firebase-cloud`](../../tree/firebase-cloud) (inklusive der Web-App als
  `index.html` für GitHub Pages) und ist der Ausgangspunkt, falls Sync später
  zurückkommen soll.
- **Aufgaben an Personen zuweisen** – aktuell gibt es keine Zuständigkeiten,
  ein Plan gilt für alle gemeinsam.
- **Erinnerungen** – die App meldet sich nicht von selbst; man sieht den
  Status nur in der App oder im Widget.
- **Historie** – gespeichert wird nur der letzte Erledigungszeitpunkt, kein
  Verlauf. Damit sind Auswertungen wie „wie oft im Monat“ nicht möglich.
