# Chapter 2: Requirements and estimation (draft)

Writer: Moamen. Rubric row: Requirements estimation.

Priority uses MoSCoW: **Must** (the app fails its objectives without it), **Should** (important, done this sprint), **Could** (extra, first to be cut). Hours are the team's estimate before the sprint; fill in the Actual column on Day 6 from each member.

## 2.1 Functional requirements

| ID | Requirement | Priority | Owner | Est. h | Actual h |
|---|---|---|---|---|---|
| F1 | Create, edit, archive and delete groups | Must | Mohammad | 4 | |
| F2 | Add, rename and delete members; no duplicate names; members with expenses cannot be deleted | Must | Mohammad | 4 | |
| F3 | Add, edit and delete expenses with payer, date and description | Must | Hassan | 6 | |
| F4 | Split an expense equally (exact to the halala) or by custom amounts | Must | Hassan, Moamen | 5 | |
| F5 | Show each member's balance; balances sum to 0 | Must | Abdullah, Moamen | 4 | |
| F6 | Suggest the fewest payments to settle (at most n − 1) | Must | Moamen, Abdullah | 5 | |
| F7 | Mark a payment as paid; balances update | Must | Abdullah | 3 | |
| F8 | Data persists after closing the app (SQLite) | Must | Fadhlallah | 8 | |
| F9 | Share a text summary (chooser + WhatsApp with fallback) | Should | Abdullah | 3 | |
| F10 | Payment history | Should | Abdullah | 2 | |
| F11 | Import a member from contacts | Should | Mohammad | 3 | |
| F12 | Tag an expense with the current location or a place picked on a map | Should | Salam | 6 | |
| F13 | Trip map with a marker per expense; open a place in Maps | Should | Salam | 4 | |
| F14 | Settle-up reminder notification that survives a reboot | Should | Ahmed | 5 | |
| F15 | CSV backup export with a notification | Could | Ahmed | 4 | |
| F16 | Arabic translation with right-to-left layout | Could | Mohammad | 3 | |
| F17 | Offline banner on the map in airplane mode | Could | Salam, Ahmed | 2 | |

## 2.2 Non-functional requirements

| ID | Requirement | Priority | How we check it |
|---|---|---|---|
| N1 | No crash: try/catch around database and intents; resolveActivity() before every implicit intent | Must | Monkey test, 5,000 events (T7) |
| N2 | Nothing slow on the UI thread: every query and the settle algorithm run on a worker thread | Must | T11 (200-expense group stays responsive) |
| N3 | Survive rotation and "Don't keep activities" without losing typed input | Must | T6 |
| N4 | Money exact: stored as integer halalas, never floating point | Must | T2 (match to the halala) |
| N5 | Readable: text ≥ 14sp, amounts 18sp bold, light and dark themes | Should | Visual check on 2 devices |
| N6 | Adding an expense takes 4 taps or fewer (plus typing) | Should | Counted in Ch. 5.2 |
| N7 | Every input validated with a clear message | Must | T5 |

## 2.3 Effort summary

| Member | Est. h |
|---|---|
| Moamen (skeleton, navigation, threads, algorithm, integration, report) | 22 |
| Fadhlallah (database, DAOs, provider) | 14 |
| Mohammad (groups, members, contacts, theme, Arabic) | 16 |
| Hassan (expense flow) | 14 |
| Abdullah (balances, settle, share, history, demo video) | 14 |
| Salam (location, maps) | 14 |
| Ahmed (notifications, receivers, service, QA) | 16 |
| **Total** | **110** |

## 2.4 Cut list (not needed, everything was merged by feature freeze)

Place picker → Arabic → custom split → airplane-mode receiver → history polish. Each cut would still have left every rubric row covered.
