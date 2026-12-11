# Hijri calendar and reminders

## Why this file is careful

The Hijri year is about eleven days shorter than the Gregorian year, so every date in it moves each year. More importantly, the start of a Hijri month in Egypt is set by sighting and announced by Dar al-Ifta, not by arithmetic. A calculation can land a day away from the announcement.

So the app never presents a computed date as the religious date.

- Every date in `data/calendar/hijri-calendar.json` is labelled `expected`.
- A month that Dar al-Ifta has announced carries `start_confirmed` and the announcement it came from. Right now that is one month: 1 Rajab 1448 = Thursday 10 December 2026.
- The confirmed value replaces the calculation in the app; the calculation is what fills the gap until the announcement exists.

## The convention

Umm al-Qura (KACST) month table, through `hijridate` 2.3.0. It is named because a calculation is only honest if you say which one it is, and it was checked against three Egyptian references (see `docs/VERIFICATION.md`). Where Egypt and Umm al-Qura diverge in a given month, the announcement wins, which is the whole point of the confirmed field.

## Dar al-Ifta: what can be read, and what cannot

Checked 2026-12-11:

- **No public API.** Their site is server-rendered HTML.
- **The confirmed current date is readable.** Every page carries a header with two spans after the labels `Hijri Date` and `Gregorian Date`, for example `2 Rajab 1448` and `Friday, 11 December 2026`. That is a stable, low-cost signal of what they currently say.
- **The statement archive is not readable this way.** The press-releases page loads no statement links in the static HTML, and statement URLs contain ids that cannot be constructed. There is no feed.
- **No published terms.** No robots.txt is served, no sitemap, no terms page found. That is neither permission nor prohibition, which is why the reading policy below is deliberately narrow.

Reading policy, and what the app should do:

1. Link to Dar al-Ifta. That is the authority, and the link is always present next to a month.
2. Read the header date at most once a day, cache it, and stop on any error. Never scrape the statement archive, never poll per screen.
3. When the header shows a new month, treat it as confirmed and show it in place of the calculation.
4. If reading fails, keep the expected date and the link. A failed read is not a reason to invent a date.

## What is scheduled

Rules live in `data/calendar/hijri-calendar.json` under `days`, dated instances under `occurrences`.

| Rule | When | Kind | Source |
| --- | --- | --- | --- |
| First of Muharram | 1 Muharram | new year | date only |
| Tasu'a | 9 Muharram | recommended fast | Dar al-Ifta fatwa 21972 |
| Ashura | 10 Muharram | recommended fast | Dar al-Ifta fatwa 21972 |
| First of Rajab | 1 Rajab | season | date only |
| Isra and Mi'raj | 27 Rajab | night | **no source, no text shipped** |
| Mid-Sha'ban | 15 Sha'ban | night | **no source, no text shipped** |
| First of Ramadan | 1 Ramadan | obligatory fast | Qur'an 2:185 |
| Laylat al-Qadr | 27 Ramadan | night | **no source, no text shipped** |
| Eid al-Fitr | 1 Shawwal | eid | date only |
| Six of Shawwal | 2 to 7 Shawwal | recommended fast | Dar al-Ifta fatwa 12497 |
| Day of Arafah | 9 Dhul-Hijjah | recommended fast | Dar al-Ifta fatwa 17228 |
| Eid al-Adha | 10 Dhul-Hijjah | eid | date only |
| Days of Tashreeq | 11 to 13 Dhul-Hijjah | fasting not allowed | date only |
| First ten of Dhul-Hijjah | 1 to 10 Dhul-Hijjah | season | date only |
| White days | 13, 14, 15 of each month | recommended fast | Dar al-Ifta fatwa 12420 |
| Mondays and Thursdays | weekly, Gregorian | recommended fast | Dar al-Ifta fatwa 19840 |

The three nights marked "no source" are dates many people observe, but the date of each is not fixed by an authenticated text, and no citation for a virtue was verified. The app shows the date and nothing else for them. They are flagged `verified: false` in the data so the UI can say so.

Each occurrence carries `notify_days_before`, which is the lead time for the reminder: two weeks for Ramadan, a week for the start of a sacred month and the first ten of Dhul-Hijjah, a few days for the Eids, one to three days for single fasts.
