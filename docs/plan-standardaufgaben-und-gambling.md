# Plan: Standardaufgaben & Gambling

Planungsdokument für zwei neue Funktionen. Punkt 3 (To-Do-Liste) steht bewusst
nur auf der Roadmap, siehe Abschnitt C.

Beides hat bereits einen Ansatzpunkt im Code – beides ist aber jeweils nur der
halbe Weg:

| Idee | Was es heute schon gibt | Was fehlt |
| --- | --- | --- |
| Standardaufgaben | `seed/Defaults.kt` legt beim allerersten Start „Wohnung“ mit 4 Bereichen und 30 Aufgaben an | Einmalig und fest verdrahtet: keine Auswahl, nicht wiederverwendbar, neue Pläne starten leer |
| Gambling | `pickRandomTask()` zieht rot → sonst gelb → sonst irgendeine und lässt die Zeile kurz aufleuchten | Kein eigenes Erlebnis, keine Gewichtung innerhalb einer Stufe, beliebig oft drückbar bis etwas Bequemes kommt |

---

## A – Standardset an Aufgaben

**Ziel:** Die App funktioniert direkt nach dem Download, und das Standardset ist
nicht mehr nur ein Einmal-Effekt, sondern ein Katalog, den man jederzeit wieder
anzapfen kann.

### A1 – Katalog statt Einmal-Seed

`seed/Defaults.kt` wird zu `seed/Catalog.kt`:

```kotlin
data class TaskTemplate(val name: String, val yellowDays: Int, val redDays: Int)
data class AreaTemplate(val key: String, val name: String, val tasks: List<TaskTemplate>)
data class PlanTemplate(val key: String, val name: String, val areas: List<AreaTemplate>)

object Catalog {
    val areas: List<AreaTemplate>   // einmal definiert
    val plans: List<PlanTemplate>   // referenzieren nur noch Bereiche
    val default: PlanTemplate       // was beim Erststart angelegt wird
}
```

Bereiche werden **einmal** definiert und von den Plan-Vorlagen nur referenziert –
sonst pflegt man „Bad“ an drei Stellen parallel.

Bestand bleibt (Küche, Bad, Flur, Zimmer), dazu neue Bereiche für den Katalog:

- **Wohnzimmer** – Staubwischen, Polster absaugen, Regal/TV abstauben, Pflanzen
  gießen, Boden saugen, Decken & Kissen ordnen
- **Wäsche & Haushalt** – Waschmaschine laufen lassen, Bettwäsche wechseln,
  Bügeln, Vorräte prüfen, Müll rausbringen, Gelber Sack/Altglas
- **Balkon** – Pflanzen gießen, Boden fegen, Möbel abwischen
- **Papierkram & Digitales** – Downloads-Ordner leeren, Fotos aussortieren,
  Backup prüfen, Post/Rechnungen ablegen, Abos durchsehen
- **Auto & Fahrrad** – Reifendruck, Innenraum ausräumen, Kette ölen, Waschen
- **Garten** – Rasen, Unkraut, Hecke, Gießen

Plan-Vorlagen: **Wohnung** (Standard, wie bisher), **WG-Zimmer** (Zimmer, Bad,
Küche, Wäsche), **Haus & Garten**, **Leer**.

### A2 – Der Katalog wird an drei Stellen genutzt

1. **Erststart** – unverändert `Seeder.seedIfEmpty()`, nur die Quelle ist jetzt
   `Catalog.default`. Kein Verhaltensunterschied für bestehende Nutzer.
2. **„Neuer Plan“** – der Dialog bekommt eine Vorlagen-Auswahl (Radio-Liste
   inkl. „Leer“). Heute erzeugt `addPlan()` immer nur einen leeren Bereich
   „Allgemein“ – genau die Lücke, die man danach von Hand füllen muss.
3. **„Bereich aus Vorlage“** – neuer Eintrag im ⋯-Menü des Plans:
   Mehrfachauswahl von Bereichen, fügt sie samt Standardaufgaben in den aktiven
   Plan ein. Das ist der Weg, um nachträglich z. B. „Balkon“ komplett bestückt
   dazuzuholen.

### A3 – Doppelte Einträge vermeiden

Beim Einfügen wird pro Bereich mit dem vorhandenen `areaNameExists()` geprüft;
für Aufgaben innerhalb eines bestehenden Bereichs braucht es einen neuen
DAO-Query `taskNamesInArea(areaId)` und einen Namensvergleich (`COLLATE
NOCASE`). Vorhandenes wird übersprungen, nicht überschrieben.

**Kein Schema-Change** – Teil A ist komplett risikofrei umsetzbar.

### A4 – Aufwand

Eine neue Datei, ein erweiterter Dialog, zwei ViewModel-Funktionen, ein
DAO-Query.

---

## B – Gambling-Funktion

**Ziel:** Der Zeitraum `yellowDays … redDays` ist das Intervall, in dem eine
Aufgabe wiederholt werden soll. Die Ziehung nimmt einem die Entscheidung ab –
und zwar so, dass man sich das Ergebnis nicht schönwürfeln kann.

### B1 – Gewichtete Ziehung statt Stufen

Neu: `domain/Draw.kt` – reines Kotlin ohne Android-Abhängigkeit, also
unit-testbar, genau wie `domain/Status.kt`.

Statt der harten Stufen (erst alle roten, sonst alle gelben) bekommt jede
Aufgabe ein Gewicht aus ihrer Position im eigenen Intervall:

```
progress = (tage - yellowDays) / (redDays - yellowDays)
           < 0  → grün      0…1 → gelb      > 1  → überfällig
```

| Zustand | Gewicht |
| --- | --- |
| grün | 0,1 → 1,0 (wächst mit der Zeit an) |
| gelb | 1,0 → 3,0 |
| rot | 3,0 → 8,0 (gedeckelt bei doppelter Überfälligkeit) |

Ausgewählt wird per kumulativer Summe über die Gewichte.

Der Unterschied zu heute ist der Reiz: Rot ist sehr wahrscheinlich, aber nicht
garantiert – und eine grüne Aufgabe verhungert nie ganz. Das ist der
„Gambling“-Anteil. Die harte Stufenlogik von heute zieht dagegen bei drei roten
Aufgaben *immer* aus genau diesen dreien.

### B2 – Kein Cherry-Picking

Ohne Bremse drückt man den Knopf so lange, bis etwas Bequemes kommt – das wäre
das Gegenteil des Ziels.

- Neue Spalte `lastDrawn: Long` an `TaskEntity`, beim Ziehen gesetzt. Innerhalb
  eines Cooldowns (Vorschlag: 6 Stunden) fällt das Gewicht auf 10 % – nicht auf
  0, sonst gibt es bei wenigen Aufgaben eine Sackgasse.
- Rerolls pro Ziehung begrenzt: **„Nochmal würfeln (2)“**, danach bleiben nur
  noch „Erledigt“ und „Später“.

### B3 – Filter „Wie viel Zeit hast du?“ (Stufe 2)

Neue Spalte `effort: Int` (1 = klein ≤ 10 min, 2 = mittel, 3 = groß), Werte
kommen aus dem Katalog aus Teil A mit. Im Dialog Chips „egal / ≤ 10 min /
mittel“, die den Pool vor der Gewichtung filtern.

Das macht die Funktion erst alltagstauglich: „Ich hab zehn Minuten, gib mir
was“ ist der häufigere Fall als „Ich hab einen freien Nachmittag“.

### B4 – Der Ziehungs-Dialog

Neu: `ui/DrawDialog.kt`. Der bestehende Button „ZUFÄLLIGE AUFGABE“ wird zu
**„AUFGABE ZIEHEN“**.

- Kurze Roll-Animation (~700 ms, Namen wechseln alle 60 ms), dann die
  Ergebniskarte.
- Karte zeigt: Statuspunkt, Aufgabenname groß, Bereich, „seit 4 Tagen · Turnus
  3–6 Tage“.
- Aktionen: **Erledigt ✓** (markiert direkt aus dem Dialog) · **Nochmal würfeln
  (n)** · **Später**.
- „Im Plan zeigen“ als Sekundäraktion – das behält das heutige Verhalten
  (Bereich aufklappen, hinscrollen, kurz aufleuchten), das bleibt vollständig
  erhalten.

### B5 – Datenbank-Migration (der kritische Punkt)

`TurnusDatabase` steht auf `version = 1` und wird mit einem blanken `.build()`
erzeugt – **ohne** Migrationen und ohne `fallbackToDestructiveMigration()`. Jede
neue Spalte lässt damit jede bestehende Installation beim Start mit einer
`IllegalStateException` abstürzen. Deshalb gehört zu Teil B zwingend:

- Version 1 → 2
- `MIGRATION_1_2`:
  `ALTER TABLE tasks ADD COLUMN lastDrawn INTEGER NOT NULL DEFAULT 0`
  `ALTER TABLE tasks ADD COLUMN effort INTEGER NOT NULL DEFAULT 2`
- `.addMigrations(MIGRATION_1_2)` in `TurnusDatabase.get()`
- `exportSchema = true` plus `room.schemaLocation`, damit künftige Migrationen
  überhaupt prüfbar sind

**Beide Spalten in einem Rutsch migrieren**, auch wenn B3 (`effort`) erst später
UI bekommt – das spart eine zweite Migration und damit einen zweiten
Fehlerpfad.

### B6 – Widget

Bleibt unverändert. Später denkbar: ein Würfel-Button im Widget, der die App mit
direkt geöffnetem Ziehungs-Dialog startet (per Intent-Extra) – Roadmap.

---

## C – Roadmap: To-Do-Liste (Punkt 3)

Bewusst zurückgestellt, aber die Entscheidungen in Teil B werden schon so
getroffen, dass es später günstig wird:

- **Mehrfachziehung** „3 Aufgaben für heute“ → die gezogene Menge *ist* die
  Tagesliste. Die gewichtete Ziehung aus B1 liefert das ohne Änderung, man zieht
  n-mal ohne Zurücklegen.
- **Einmalige Aufgaben** ohne Turnus: Spalte `kind` (RECURRING / ONE_OFF).
  Erledigen löscht sie, statt das Intervall zurückzusetzen.
- **Tabelle `todo_items`** für die aktuelle Liste, damit sie einen Neustart
  überlebt.

---

## Umsetzungsreihenfolge

1. **Stufe 1 – Katalog** (kein Schema-Change, kein Risiko)
   `Catalog.kt`, Vorlagenauswahl bei „Neuer Plan“, „Bereich aus Vorlage“.
   → Punkt 1 fertig.
2. **Stufe 2 – Ziehung** (der Kern)
   Migration auf DB v2, `domain/Draw.kt` mit Gewichtung und Cooldown,
   Ziehungs-Dialog mit Reroll-Limit.
   → Punkt 2 fertig.
3. **Stufe 3 – Feinschliff**
   Effort-Chips, Unit-Tests für Katalog und Gewichtung (Test-Setup existiert
   noch nicht und müsste angelegt werden), README, `versionCode` hochzählen.

Stufe 1 und 2 sind unabhängig voneinander – Stufe 1 kann sofort released
werden.

---

## Offene Entscheidungen

1. **Pool der Ziehung** – nur aktiver Plan oder alle Pläne?
   *Vorschlag:* aktiver Plan, dazu ein Schalter „alle Pläne“ im Dialog.
2. **Anzahl Rerolls** – 2, oder unbegrenzt mit sichtbarem Zähler?
   *Vorschlag:* 2, sonst verliert die Funktion ihren Sinn.
3. **Grüne Aufgaben ziehbar?**
   *Vorschlag:* ja, mit kleinem Gewicht – sonst ist der Knopf nutzlos, solange
   alles grün ist (heute fällt der Code genau deshalb auf „irgendeine“ zurück).
4. **`effort` jetzt oder später?**
   *Vorschlag:* Spalte jetzt mitmigrieren, UI in Stufe 3.
5. **Erststart** – heute bekommt jede Seed-Aufgabe `lastDone = jetzt`, es ist
   also tagelang alles grün.
   *Vorschlag:* so lassen. Die Alternative (Zeitstempel künstlich zurückdatieren)
   würde der Liste ein „vor 5 Tagen erledigt“ andichten, das nie stattgefunden
   hat. Mit Entscheidung 3 ist der Ziehungs-Knopf trotzdem ab Sekunde eins
   sinnvoll.
