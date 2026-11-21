# Chapter 3: Database design (draft)

Writer: Fadhlallah. Rubric rows: Database (SQLite), Content Providers (expose).

## 3.1 Why raw SQLite

The app stores everything on the phone in one SQLite database (`splitapp.db`), created by `SplitDbHelper extends SQLiteOpenHelper` (Lecture 8). We write the SQL ourselves instead of using Room, so the grader can see every table, key and query. Writes use `ContentValues`; reads use a `Cursor`.

All database work runs on a worker thread (`AppExecutors.runInBackground`), never on the UI thread.

## 3.2 ER diagram

```mermaid
erDiagram
    GROUPS ||--o{ MEMBERS : has
    GROUPS ||--o{ EXPENSES : has
    GROUPS ||--o{ SETTLEMENTS : has
    MEMBERS ||--o{ EXPENSES : "pays (payer_id)"
    EXPENSES ||--|{ EXPENSE_SHARES : "split into"
    MEMBERS ||--o{ EXPENSE_SHARES : owes
    MEMBERS ||--o{ SETTLEMENTS : "pays (from_member)"
    MEMBERS ||--o{ SETTLEMENTS : "receives (to_member)"

    GROUPS {
        INTEGER _id PK
        TEXT name
        TEXT type
        TEXT currency
        INTEGER archived
        INTEGER created_at
    }
    MEMBERS {
        INTEGER _id PK
        INTEGER group_id FK
        TEXT name
        TEXT phone
    }
    EXPENSES {
        INTEGER _id PK
        INTEGER group_id FK
        INTEGER payer_id FK
        INTEGER amount
        TEXT description
        INTEGER date
        TEXT split_mode
        REAL lat
        REAL lng
        TEXT place_name
        INTEGER created_at
    }
    EXPENSE_SHARES {
        INTEGER expense_id PK
        INTEGER member_id PK
        INTEGER share
    }
    SETTLEMENTS {
        INTEGER _id PK
        INTEGER group_id FK
        INTEGER from_member FK
        INTEGER to_member FK
        INTEGER amount
        TEXT status
        INTEGER paid_at
        INTEGER remind_at
    }
```

_(Export this diagram as an image for the Word report: paste it into mermaid.live and download a PNG.)_

## 3.3 Tables

| Table | Purpose | Keys and rules |
|---|---|---|
| `groups` | A trip, flat or other group | `_id` primary key; `name` required; `archived` 0/1 |
| `members` | People in a group | `group_id` → groups, **ON DELETE CASCADE**; `UNIQUE(group_id, name)` stops duplicate names |
| `expenses` | Something one member paid | `group_id` → groups (cascade); `payer_id` → members; `CHECK(amount > 0)`; optional `lat`/`lng`/`place_name` |
| `expense_shares` | How much of an expense each participant owes | Primary key `(expense_id, member_id)`; `expense_id` → expenses (cascade) |
| `settlements` | Payments between members | `status` is `paid` (changes balances) or `pending` (only remembers a reminder time) |

**Money is an INTEGER number of halalas** (12.50 SAR = 1250), never a floating-point number, so sums are exact to the halala.

**Foreign keys** are off by default in SQLite. `SplitDbHelper.onConfigure()` turns them on every time the database opens, so the cascades and references are really enforced.

## 3.4 Transactions

An expense and its shares must be saved together. `ExpenseDao.insert()` and `update()` wrap both in `beginTransaction()` / `setTransactionSuccessful()` / `endTransaction()`. If any share fails, nothing is saved, so the database never holds an expense whose shares are missing.

## 3.5 Upgrade path

`DATABASE_VERSION` is 2. `onUpgrade()` migrates one version at a time and keeps the user's data:

| Version | Change |
|---|---|
| 1 | The five tables |
| 2 | Indexes on `members.group_id`, `expenses.group_id`, `settlements.group_id` (fast lists in big groups, test T11) |

A new install runs `onCreate()`, which already includes every version's changes.

## 3.6 Content Provider

`SplitProvider extends ContentProvider` exposes the data read-only (Lecture 9). A `UriMatcher` maps each URI to a query:

| URI | Returns |
|---|---|
| `content://com.team.splitapp.provider/groups` | All groups |
| `content://com.team.splitapp.provider/groups/#` | One group |
| `content://com.team.splitapp.provider/groups/#/members` | Members of a group |
| `content://com.team.splitapp.provider/groups/#/expenses` | Expenses of a group, with the payer's name |

It is registered in the manifest with `android:exported="false"`, so only our own app can use it. `BackupService` reads a group through it with `getContentResolver().query(...)` to write the CSV export (Chapter 5.5).

## 3.7 Screenshots to add

- [ ] The database file opened in Android Studio's App Inspection → Database Inspector, showing the five tables
- [ ] A row in `expense_shares` for the hand example (Dinner split 100.00 / 100.00 / 100.00)
