# Chapter 5.3: Balances, settle, share and history (draft)

Writer: Abdullah. Rubric row: Intents (resolve test).

## What it does

- **Balances tab:** each member's balance. Green "is owed" when positive, red "owes" when negative.
- **Settle tab:** the fewest payments that settle everyone. **Mark paid** (with confirmation) records a payment, and balances move toward zero.
- **Share summary / Send on WhatsApp:** sends a text with every balance and the suggested payments.
- **History** (group menu): every recorded payment, newest first.

## Techniques used

| Technique | Where |
|---|---|
| Implicit intent `ACTION_SEND` + `Intent.createChooser` | `SettleFragment.shareWithChooser()` |
| Resolve test | `intent.resolveActivity(getPackageManager()) != null` before every `startActivity` |
| Package-targeted intent with fallback | `shareOnWhatsApp()` calls `setPackage("com.whatsapp")`; if it does not resolve, shows a message and opens the chooser |
| `<queries>` in the manifest | Android 11+ only lets `resolveActivity()` see apps we declare: `SEND text/plain` and the WhatsApp package |
| Background thread | The settle algorithm and the summary text are built on a worker thread |
| DialogFragment | Confirm before Mark paid |

## Edge cases

| Case | What the app shows |
|---|---|
| No expenses yet | Balances: "Add expenses to see who owes what." Settle: "Everyone is settled up." |
| Everyone settled (all balances 0) | Balances lists every member as "settled". Settle: "Everyone is settled up." |
| Single member | Their balance is always 0, shown as "settled"; no payments |
| Remind me with nothing owed | Message "Everyone is settled up."; no alarm set |
| Reminder fires after everyone paid | No notification (the receiver checks first) |
| WhatsApp not installed (T8) | "WhatsApp is not installed. Choose another app." then the chooser |
| No app can share text | Message instead of a crash |

## Hand-check (success criteria 2 and 3)

Ahmed pays 300 SAR dinner for Ahmed, Salam and Hassan; Salam pays 90 SAR coffee for Salam and Hassan. The app shows Ahmed +200.00, Salam −55.00, Hassan −145.00, and suggests: Hassan pays Ahmed 145.00, Salam pays Ahmed 55.00. That is two payments instead of three. (Debug menu → Load demo data creates this group.)

## Screenshots to add

- [ ] Balances tab (green and red)
- [ ] Settle tab before and after Mark paid
- [ ] Chooser opened by Share summary
- [ ] The WhatsApp fallback message
- [ ] History screen
