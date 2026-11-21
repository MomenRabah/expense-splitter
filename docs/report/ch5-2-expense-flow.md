# Chapter 5.2: Expense flow (draft)

Writer: Hassan. Rubric rows: Input validation, Fragments.

## What it does

From the Expenses tab, **Add expense** (action bar) opens the expense form. The user enters a description and amount, chooses who paid, the date, who shares it, and optionally a place, then taps **Save**. Tapping an expense in the list (or long-press → Edit) opens the same form filled in. Long-press → Delete asks for confirmation first.

## Techniques used

| Technique | Where |
|---|---|
| Dynamic fragment + back stack (Lecture 7) | `GroupActivity.openExpenseForm()` replaces the tab with `AddExpenseFragment` and calls `addToBackStack`, so Back returns to the tabs |
| Fragment arguments | `AddExpenseFragment.newInstance(expenseId)` puts the id in a `Bundle` (add vs. edit) |
| DialogFragment (Lecture 7) | `DatePickerFragment` wraps a `DatePickerDialog`; `ConfirmDialogFragment` confirms a delete |
| ListView + ArrayAdapter | `ExpenseAdapter` shows each expense as a card, newest first |
| Context menu | Long-press on an expense: Edit / Delete |
| Spinner, CheckBox, RadioGroup | Payer, participants, equal/custom split |
| Background thread | Loading members and saving run in `AppExecutors.runInBackground` |
| SQLite transaction | The expense and its shares are saved together (`ExpenseDao.insert` / `update`) |
| Landscape layout | `layout-land/fragment_add_expense.xml`: details on the left, split on the right |

## Input validation (test T5)

| Input | Result |
|---|---|
| Empty description | Error on the field: "This field is required"; nothing saved |
| Amount 0, −5, 12.345 or empty | Error on the field: "Enter an amount greater than 0 with at most 2 decimals" |
| No participant ticked | Message: "Choose at least one person to split with" |
| Custom share 0, empty or 3 decimals | Error on that share field |
| Custom shares do not add up | Message: "Shares add up to X but the amount is Y" |
| Group has no members | Message, and the form closes back to the tabs |

Equal splits use `BalanceCalculator.splitEqually`, which gives leftover halalas to the lowest member ids, so the shares always add up exactly to the amount (100.00 / 3 → 33.34, 33.33, 33.33).

## Rotation (test T6)

Description and amount keep their text because their views have ids. Everything else is saved in `onSaveInstanceState`: the date, the place, the payer, which participants are ticked and the custom share amounts. Because members load on a background thread, the saved values are put back once the list is loaded. Tested with Developer options → "Don't keep activities".

## 4-taps check (N6)

From the groups list, adding an equal-split expense:

1. Tap the group
2. Tap **Add expense**
3. Type description and amount (typing, no taps needed; everyone is ticked by default and the payer is the first member)
4. Tap **Save**

**3 taps** plus typing, within the target of 4.

## Screenshots to add

- [ ] Empty form (portrait) and form in landscape
- [ ] Each validation error from the table above
- [ ] Custom split with share fields visible
- [ ] Expense list with 3+ expenses
