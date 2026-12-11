# SplitApp

SplitApp is an Android app for splitting group expenses: a trip, a shared flat, a dinner. Each member's balance is worked out automatically, and the app suggests the fewest payments that settle everyone. It was built for the CS 526 Mobile Applications course and uses only techniques taught in the lectures.

## Tech stack

| Item | Value |
|---|---|
| Language | Java 11 |
| Min / target SDK | 24 (Android 7.0) / 34 |
| Build | Gradle with the Android Gradle Plugin (`app/build.gradle`, versions in `gradle/libs.versions.toml`) |
| Libraries | `androidx.appcompat`, `androidx.constraintlayout` |
| Database | SQLite through `SQLiteOpenHelper` (no Room) |
| UI | Activities, Fragments, `ListView` + `ArrayAdapter`, options and context menus, `DialogFragment` |
| Threads | `Thread` + main-thread `Handler` (no ViewModel or LiveData) |
| Maps | Map intents to the phone's maps app (no Maps SDK, no API key) |

## Build and run

1. Open the project folder in Android Studio.
2. Let Gradle sync.
3. Run the `app` configuration on a phone or an emulator.

The app needs no API key and no configuration. Debug builds have a **Load demo data** menu item on the groups list. It creates a "Demo trip" group with three members and two expenses.

## Project structure

```
app/src/main/java/com/team/splitapp/
├── ui/
│   ├── main/       Groups list (launcher screen)
│   ├── group/      One group: tabs, expense form, balances, settle, members, history
│   └── common/     ConfirmDialogFragment, shared by every screen
├── data/           SQLite: contract, helper, DAOs, repository, content provider, demo data
├── model/          Plain data classes: Group, Member, Expense, ExpenseShare, Settlement
├── logic/          Plain Java: Money, BalanceCalculator, DebtSimplifier, Transfer
├── location/       Current location, place search, trip places, map intents
├── notify/         Notifications, reminder alarms, receivers, CSV backup service
└── util/           AppExecutors (threads), Extras (intent keys)
```

### `ui/main`: groups list

| Class | Role |
|---|---|
| `MainActivity` | Launcher. Lists the groups in a `ListView`, with an options menu (Create group, Show archived, Load demo data) and a long-press context menu (Edit, Archive, Delete). |
| `GroupAdapter` | `ArrayAdapter<Group>`. Draws each group as a card: name, member count (plurals) and type. |
| `CreateGroupDialogFragment` | `DialogFragment` to create or edit a group. It reports back through a `Listener` interface. |

### `ui/group`: one group

| Class | Role |
|---|---|
| `GroupActivity` | Opened with an explicit intent carrying `group_id`. Four tab buttons swap fragments in `fragment_container` with `FragmentTransaction.replace`. The expense form and history open on top using the back stack. It also shows the CSV export progress bar. |
| `ExpensesFragment` + `ExpenseAdapter` | Expenses tab: tap to edit, long-press to delete. |
| `AddExpenseFragment` | Add/edit form: validation, equal or custom split, date picker, location. A landscape layout is in `layout-land/`. The half-filled form survives rotation through `onSaveInstanceState`. |
| `BalancesFragment` + `BalanceAdapter` + `MemberBalance` | Balances tab: green "is owed", red "owes". |
| `SettleFragment` + `TransferAdapter` | Settle tab: suggested payments, Mark paid, Share summary, Send on WhatsApp, Remind me. |
| `MembersFragment` + `MemberAdapter` + `AddMemberDialogFragment` | Members tab: add, rename, delete, import from contacts. |
| `HistoryFragment` + `HistoryAdapter` | Every payment marked as paid. |
| `DatePickerFragment`, `TimePickerFragment` | `DialogFragment` wrappers for the date and time pickers. |

### `data`: database layer

| Class | Role |
|---|---|
| `SplitContract` | Table and column name constants. |
| `SplitDbHelper` | `SQLiteOpenHelper`. Turns on foreign keys in `onConfigure`, creates the tables in `onCreate`, and upgrades step by step in `onUpgrade` (version 2 adds indexes). It is a singleton. |
| `GroupDao`, `MemberDao`, `ExpenseDao`, `SettlementDao` | SQL for each table, using `ContentValues` and `Cursor`. `ExpenseDao` saves an expense and its shares in one transaction. |
| `SplitRepository` | The single entry point for screens. It holds the DAOs and computes balances and transfers. It is a singleton. |
| `SplitProvider` | Read-only `ContentProvider` with a `UriMatcher`, used by the backup service. It is not exported. |
| `DemoData` | Inserts the demo group (debug builds only). |

### `logic`: pure Java, no Android code

| Class | Role |
|---|---|
| `Money` | Amounts are stored as `long` **halalas** (1 SAR = 100 halalas), so there are no rounding errors. `parse("12.50")` returns 1250; invalid input returns -1. `format()` turns halalas back into text. |
| `BalanceCalculator` | `balance = paid − own shares + payments sent − payments received`. `splitEqually()` gives leftover halalas one each to the lowest member ids, so shares always add up to the total. |
| `DebtSimplifier` | Greedy settle algorithm: the largest debtor pays the largest creditor, repeated until everyone is at 0. It needs at most n − 1 payments. |
| `Transfer` | One suggested payment: from, to and amount. |

### `location`

| Class | Role |
|---|---|
| `LocationHelper` | Current position from `LocationManager` (last known position, or one fresh fix with a 15-second timeout). `Geocoder` turns coordinates into a place name, and a typed name into places. Both run on a worker thread. |
| `PlaceSearchActivity` + `PlaceAdapter` | Search a place by name. It is started for a result from the expense form. |
| `TripPlacesActivity` | Lists every expense that has a place. Tap one to open it in the maps app, or tap **Show all on map** to see a route through all of them. It shows an offline banner in airplane mode. |
| `MapIntents` | Builds `geo:` intents and Google Maps route links (`ACTION_VIEW`), and checks `resolveActivity()` before starting them. |

### `notify`

| Class | Role |
|---|---|
| `NotificationHelper` | Creates the notification channel, handles the `POST_NOTIFICATIONS` permission (Android 13+), and shows notifications. |
| `ReminderScheduler` | Sets or cancels the "time to settle up" alarm (`AlarmManager.setAndAllowWhileIdle`). |
| `ReminderReceiver` | Fires the reminder notification. It uses `goAsync()` to read the database off the main thread. |
| `BootReceiver` | On `BOOT_COMPLETED`, sets every saved reminder again. |
| `AirplaneModeReceiver` | Dynamic receiver, registered in `onStart` and unregistered in `onStop`. |
| `BackupService` | Started service that exports a group to CSV through `SplitProvider`, sends progress broadcasts for the progress bar, shows a result notification, and then calls `stopSelf(startId)`. |

### `util`

| Class | Role |
|---|---|
| `AppExecutors` | `runInBackground(Runnable)` starts a worker `Thread`. `runOnMainThread(Runnable)` posts to a `Handler` on the main looper. |
| `Extras` | Shared intent extra keys (`group_id`) and `NO_ID`. |

## Database

File `splitapp.db`, schema version 2. Every table has an `_id INTEGER PRIMARY KEY AUTOINCREMENT`, except `expense_shares`, whose key is `(expense_id, member_id)`.

```
groups ─┬─< members
        ├─< expenses ─< expense_shares >─ members
        └─< settlements (from_member, to_member → members)
```

| Table | Main columns | Rules |
|---|---|---|
| `groups` | name, type (`trip`/`home`/`other`), currency, archived (0/1), created_at | |
| `members` | group_id, name, phone | `UNIQUE(group_id, name)`; deleted with the group |
| `expenses` | group_id, payer_id, amount (halalas), description, date, split_mode (`equal`/`custom`), lat, lng, place_name | `CHECK(amount > 0)`; deleted with the group |
| `expense_shares` | expense_id, member_id, share (halalas) | Deleted with the expense; shares add up to the expense amount |
| `settlements` | group_id, from_member, to_member, amount, status (`paid`/`pending`), paid_at, remind_at | Only `paid` rows change balances; `pending` rows store reminder times |

- Foreign keys are switched on in `onConfigure`, so `ON DELETE CASCADE` works.
- A member who paid for an expense, shares one, or appears in a payment cannot be deleted.
- Dates are stored as milliseconds since 1970, and booleans as 0/1.

### Content provider URIs (read-only)

```
content://com.team.splitapp.provider/groups
content://com.team.splitapp.provider/groups/{id}
content://com.team.splitapp.provider/groups/{id}/members
content://com.team.splitapp.provider/groups/{id}/expenses
```

## Threading

The UI thread never touches the database or the network. Every query, the settle algorithm, geocoding and the CSV export follow this pattern:

```java
AppExecutors.runInBackground(new Runnable() {
    public void run() {
        final ArrayList<Group> loaded = repository.getGroups().getAll(false); // worker thread
        AppExecutors.runOnMainThread(new Runnable() {
            public void run() {
                groups.clear();                  // UI thread
                groups.addAll(loaded);
                adapter.notifyDataSetChanged();
            }
        });
    }
});
```

Fragments check `isAdded()`, and activities check `isFinishing()`, before touching views in the callback.

## Intents

| Intent | Where | Type |
|---|---|---|
| Open a group (`group_id` extra) | Groups list → `GroupActivity` | Explicit |
| Search a place | Expense form → `PlaceSearchActivity` | Explicit, started for a result |
| Trip places | `GroupActivity` → `TripPlacesActivity` | Explicit |
| Pick a contact | `ACTION_PICK` on `ContactsContract.Contacts.CONTENT_URI` | Implicit |
| Share summary | `ACTION_SEND` text + chooser | Implicit |
| Send on WhatsApp | `ACTION_SEND` with `setPackage("com.whatsapp")`; falls back to the chooser | Implicit |
| Show a place | `ACTION_VIEW` `geo:lat,lng?q=lat,lng(label)` | Implicit |
| Show the trip route | `ACTION_VIEW` `https://www.google.com/maps/dir/?api=1&…` | Implicit |

Every implicit intent is checked with `resolveActivity()` first, and the manifest's `<queries>` block lists them so the check works on Android 11+.

## Main flows

1. **Launch:** `MainActivity.onCreate` builds the views, creates the notification channel and asks for notification permission. `onResume` then loads the groups on a worker thread and fills the `ListView`.
2. **Add an expense:** the form validates the amount (`Money.parse`), the description, at least one participant, and custom shares that add up to the total. It then saves the expense and its shares in one transaction and pops the back stack.
3. **Balances and settle:** `SplitRepository.computeBalances()` adds up the expenses, shares and paid settlements, and `DebtSimplifier.simplify()` turns the balances into transfers. **Mark paid** inserts a `paid` settlement, so the balances update.
4. **Reminder:** the time picker → `ReminderScheduler` sets the alarm and saves `remind_at` → `ReminderReceiver` shows the notification. After a restart, `BootReceiver` sets it again.
5. **CSV backup:** the group menu → `BackupService` reads the expenses through `SplitProvider`, writes `Android/data/com.team.splitapp/files/backups/<group>_<date>.csv` (UTF-8 with a BOM so Excel shows Arabic correctly), and broadcasts progress that `GroupActivity` shows in a horizontal `ProgressBar`. A notification gives the file's location.

## Resources

| Folder | Contents |
|---|---|
| `layout/` | One layout per screen, fragment, dialog and list row (`item_*.xml`) |
| `layout-land/` | Landscape expense form (details and split side by side) |
| `menu/` | Options menus (`menu_main`, `menu_group`) and long-press menus (`context_*`) |
| `values/` | Strings, colours, sizes (`dimens.xml`), shared styles (`styles.xml`), theme |
| `values-ar/` | Arabic translation, including the Arabic plural forms |
| `values-night/` | Dark-mode colours |
| `drawable/` | Card background (`bg_card.xml`), notification icon |

- **Theme:** `Theme.AppCompat.DayNight.DarkActionBar`, so it follows the phone's dark mode.
- **Right-to-left:** `supportsRtl="true"`, start/end attributes and `textAlignment="viewStart"` mirror every screen in Arabic.
- **Rotation:** fragments are restored by the `FragmentManager`, and the selected tab, the form fields and the search results are kept in `onSaveInstanceState`.

## Permissions

| Permission | Why |
|---|---|
| `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` | "Use my location" in the expense form (asked at run time) |
| `READ_CONTACTS` | Import a member from contacts (asked at run time) |
| `POST_NOTIFICATIONS` | Reminders and backup results on Android 13+ (asked at run time) |
| `RECEIVE_BOOT_COMPLETED` | Set reminders again after a restart |

If any of these permissions is refused, the app keeps working without that feature.
