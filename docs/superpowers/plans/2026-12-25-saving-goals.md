# Saving Goals Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Version 1.3 has a Saving page with goals, reached from a bottom bar, that typed lines and AI advice understand.

**Architecture:** Goals and their moves are tables. A goal is never removed, only closed, so the total stays right. Home and
Saving are two tabs of one page with one view model, so the typing box, results and advice are shared. The phone reads clear
saving lines, and Gemini gets two more directions (SAVE, TAKE) for the rest.

**Tech Stack:** Kotlin, Compose, Room, Robolectric. No new libraries.

**Spec:** docs/superpowers/specs/2026-12-25-saving-goals-design.md

Dika approved the design on 2026-12-25 and was told that coding follows directly. Built in one session.

## Global Constraints

- `versionCode` 4, `versionName` "1.3", same `applicationId` and signing key. Starts from 1.1; the 1.2 branch is merged in before release.
- Saving never changes the percent spent. A question is never saved. Version 1 and 2 backups must restore.
- Google gets goal names when it reads a line, and goal figures only after a new one-time consent.

## Review Focus

- Updating from a 1.1 database: entries and total stay (migration test on a real version 2 file).
- "add 100k to laptop bag" with a goal called Laptop must not go to Laptop without the AI looking.
- Undoing a save after that money was taken out again: refused, never a goal below zero.
- Buying for more or less than was saved: money left is right, and the percent ignores the saved part.
- A total set before or after saving: closing a goal always gives back what it held.

## Tasks

- [ ] **1. Goals in the database** `model/Goals.kt`, `data/GoalRows.kt`, `data/AppDatabase.kt` (version 3), `data/MoneyRepository.kt`, `backup/BackupCodec.kt` (version 3), `advice/Alerts.kt`.
  `Goal(id, name, target, month, closed)`, `GoalMove(id, goalId, amount, day, at, bought)`, `GoalProgress(goal, saved)`, `Entry.fromGoal`;
  `repo.goals(): Flow<List<GoalProgress>>` (open ones), `saveGoal(id, name, target, month)`, `save(drafts, moves): Saved`, `undo(Saved)`,
  `closeGoal(id, day)`, `buyGoal(id, price, categoryId, day)`, `reopen(Closed)`; `neededPerMonth`, `goalNote`; `MonthSummary.share(money)`.
  Tests: GoalRepositoryTest, GoalsTest, BackupCodecTest, AlertsTest.
- [ ] **2. Saving lines** `text/SavingLine.kt`, `record/EntryRecorder.kt`, `ai/*`, `text/Questions.kt`.
  `readSaving(part, goals, today): SavingRead?`; `Ask.saving`; `RecordResult.NoGoal`, `RecordResult.NotEnough`. Tests: SavingLineTest, EntryRecorderTest, GeminiClientTest.
- [ ] **3. Saving advice** `advice/MoneyFacts.kt`, `data/ChoiceStorage.kt`: goal figures, second consent. Test: MoneyFactsTest.
- [ ] **4. Pages** `ui/goals/*`, `ui/month/*`, `ui/AppRoot.kt`: bottom bar, Saving, goal page, goal form, buy dialog. Test: SavingScreenTest.
- [ ] **5. Release** README, merge 1.2, version, full tests, lint, screenshots to look at, signed file, signature compared with 1.1.
