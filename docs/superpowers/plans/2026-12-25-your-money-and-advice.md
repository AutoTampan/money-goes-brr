# Your Money, Alerts and AI Advice Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** Version 1.1 shows the money left, percent spent, latest entries and alerts, answers money questions in the same box, and can hide amounts.

**Architecture:** The total is one database row and money left is worked out in SQL, so it can't drift. Alerts, question words and advice figures are pure functions. Gemini first says whether a line is entries or a question, and only then gets figures.

**Tech Stack:** Kotlin, Compose, Room, OkHttp, Robolectric. No new libraries.

**Spec:** docs/superpowers/specs/2026-12-25-your-money-and-advice-design.md

Dika approved the design and said "ok make it all" on 2026-12-25. Built in one session.

## Global Constraints

- `versionCode` 2, `versionName` "1.1", same `applicationId` and signing key. Entries on the phone must survive the update.
- Version 1 backups must restore. The entry list never goes to Gemini. A question is never saved.
- Alert limits: below zero, over 80%, over 50%, one category over half with at least 5 spending entries.

## Review Focus

- Updating the app over 1.0 data: entries stay (migration test on a real version 1 file).
- "yesterday coffee 15k" typed after setting the total: money left doesn't change.
- Negative money: shown as "-Rp5.000", and never divides by zero in the percent.
- A question that fails halfway: text stays in the box, nothing saved, no totals sent without consent.
- Hidden amounts: real digits are not on screen or in what screen readers get, including inside advice.

## Tasks

- [x] **1. Total** `data/AppDatabase.kt`, `data/MoneyRepository.kt`, `backup/BackupCodec.kt`, `model/Model.kt`, `text/Amounts.kt`.
  `Total(amount, day, setAt)`; `repo.setTotal(amount: Long, day: LocalDate)`; `repo.money(): Flow<Long?>`;
  `repo.usualPerDay(today): Long?` (30-day average, null under 7 days); `Snapshot.total`; `formatRupiah` handles negatives.
  Tests: MoneyRepositoryTest, BackupCodecTest, AmountsTest.
- [x] **2. Alerts** `advice/Alerts.kt`, `data/ChoiceStorage.kt`. `spentShare(spent, money): Double?`;
  `alertFor(summary, money, spendingCount, closed): Alert?`; `ChoiceStorage.hidden`, `.closedAlerts(month)`, `.adviceAllowed`. Test: AlertsTest.
- [x] **3. Questions and advice** `text/Questions.kt`, `advice/MoneyFacts.kt`, `ai/AiReader.kt`, `ai/GeminiClient.kt`, `record/EntryRecorder.kt`.
  `looksLikeQuestion(line)`; `AiReader.read(...): AiLine(kind, entries)`; `AiReader.advise(question, facts): String`;
  `RecordResult.Question`, `RecordResult.Unsure`; `record(line, spent = false)`; `checkAdvice` drops sentences with an amount the app didn't give.
  Tests: QuestionsTest, MoneyFactsTest, GeminiClientTest, EntryRecorderTest.
- [x] **4. Main screen** `ui/month/*`, `ui/parts/*`. Ring with money, set-money dialog, latest entries, alert card, advice card, "did you spend this" card, consent.
  Test: MonthScreenTest.
- [x] **5. Hide amounts** `ui/parts/MoneyText.kt`, `ui/AppRoot.kt`. `MoneyText(text)` swaps every amount for one fixed blurred shape. Test: MonthScreenTest.
- [x] **6. Release** README, version, full tests, lint, screenshots to look at, signed file, signature compared with 1.0.
