# LaLearn

An offline Android app for learning **HSK 3.0** Chinese vocabulary (Levels 1–9, 10,000+ words) with bilingual **Vietnamese & English** definitions.

## Features

- **Full HSK 3.0 Vocabulary:** Covers HSK 1–6 and HSK 7–9 with concise meanings for practice and detailed bilingual entries in the Library.
- **Practice Modes:** Flashcards, multiple-choice, reverse choice, typing (Hanzi or numeric Pinyin), listening, tone drill, and timed matching.
- **Hanzi Stroke Order:** Step-by-step stroke animations and interactive writing practice.
- **Offline Search & Audio:** Instant search by Hanzi, Pinyin, Vietnamese, or English, plus offline pronunciation.
- **Progress & Utilities:** Streaks, mistake notebook, bookmarks, notes, home screen widget, reminders, JSON backup, dark mode, and in-app updates via GitHub Releases.

## Build

Requires Android Studio (Android SDK 37, JDK 21+).

```bash
git clone https://github.com/imnotnahn/LaLearn.git
cd LaLearn
./gradlew assembleRelease
```

## Acknowledgements

Special thanks to the open-source projects that made this app possible:

- [complete-hsk-vocabulary](https://github.com/drkameleon/complete-hsk-vocabulary) — HSK 3.0 wordlists & dictionary data
- [Make Me a Hanzi](https://github.com/skishore/makemeahanzi) — Hanzi stroke order vector data
- [CC-CEDICT](https://cc-cedict.org/) — Open Chinese–English dictionary
- [Open Spaced Repetition (FSRS)](https://github.com/open-spaced-repetition/fsrs4anki) — Spaced repetition scheduling research
- [Noto Serif](https://fonts.google.com/noto/specimen/Noto+Serif) — Open-source serif font
