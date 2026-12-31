# Changelog

All notable changes to Leftovers. Download any version from
[Releases](https://github.com/saisaharsh3/Leftovers/releases).

## Unreleased

## 1.12.0

Two things you asked for and a few smaller ones. It installs over 1.11.1 and keeps your data. New things are pointed out once, where you'll find them.

- **An entry can last a while** (#106): a week of groceries doesn't eat today's Safe to spend. + → Lasts picks 3 days, a week, 2 weeks, a month or any number up to 31, and Safe to spend takes a share each day, never past the budget month. Totals still count it all on its day
- **Paid by someone**: when a friend pays for something of yours, like a snack when they still owe you for dinner, + → the account → Paid by someone. It's your spending, no account changes, and it comes off what they owe you, or you owe it to them. Money owed and a person's card on Home have *Bought you something? Take it off* under anyone who owes you
- **Correct a balance** (#104): Balance off? Correct it, on an account, sets it to what the bank really shows, and the difference is kept as a correction, not spending
- **Subscriptions widget** (#105): the subscriptions and bills charged next, in any size
- **Speak it listens in the app** (#98), with a ring that moves with your voice and the words as they're heard
- **Groups can be renamed** (#102) by tapping the name in Activity, and money lent or borrowed can be held and picked like entries
- **Edit the whole bill** from a share of a split bill in Money owed, to change its total and everyone's shares at once
- **The assistant** can add something a friend paid for you and an entry that lasts a few days, and deleting a bill there takes it off Money owed too
- **Detection keywords** are in Settings when only payment apps are read, and apply to their notifications too (#103)
- **Samsung One UI 7+:** the Glass widgets leave the blur to One UI, as its own widgets do (#99)

## 1.11.1

A smaller update to 1.11.0, mostly things you asked for. It installs over 1.11.0 and keeps your data.

- **Pick several entries** (#102): hold one in Activity or on Home, pick more, then group them (a trip, a party), delete them with Undo, share them, or change their category, account or day together
- **Hold + for more** (#98): Speak it ("spent 250 on coffee yesterday"), Photo of a receipt, Income or Transfer, fanned out over the button
- **Repeats can end** (#97): a subscription, bill or income can have a last day, and a repeating transfer can go every 1, 3, 6 or 12 months and stop, like an RD. A transfer can also be set for one later day, like an FD maturing
- **A currency for each goal and shopping item** (#101): a target or price stays in what it's sold in and counts at your rate, with Get today's rate when you ask
- **Money lent, borrowed and paid back** shows in Activity and Home's Recent on its day, in no total, like a transfer
- **Months follow the budget's start day** (#96) in Insights and Activity, and **Insights opens on the range picked last time** (#100)
- **Categories can be starred and put in your own order** (#93), and Needs, Wants or Savings alone is enough to save (#92)
- **Detected payments** keep a foreign amount in its currency, and ATM cash, a card's bill and money to your own account become transfers
- **Samsung One UI 7+:** the Glass widgets blur what's behind them (#99)
- Sound levels you can tell apart, haptics that rise from Low to High on every phone, and a goal's long amount stays inside its ring
- Fixed: opening an entry to change it could close the app on some phones

## 1.11.0

Transfers, Insights, own and owe, and a dial for every amount. It installs over 1.10.1 or any 1.11.0 pre-release and keeps your data. Thank you to everyone who tested the pre-releases ([#90](https://github.com/saisaharsh3/Leftovers/issues/90)).

**The big ones**

- **Transfers have their own page** (#52, #83): Spending | Income | Transfer on the add screen, with swap, both balances before and after, Pay off and All of it; repeating transfers every month; and transfers between currencies that keep what the bank really gave
- **Own & owe:** Accounts shows what you own and what you owe, with net worth at the top. An account can be cash or bank, investments, things you own, a credit card or a loan
- **Insights redesigned:** balance over time (#72), money in and out, any period, several accounts or categories at once, and a financial health score (#73)
- **Subscriptions every so many days, weeks, months or years** (#89, #91), and a bill can be paid early (#85)
- **Amounts on a dial**, categories on a wheel, accounts as cards, and pop-ups that float, with sounds and haptic feedback you can tune
- **A shopping list** with prices, aisles and a spend limit, added to your spending in one go
- **Add from a bank message:** share one into Leftovers or paste it on the add screen (#76), and keypad sums you can touch (#79)
- **Safe to spend is never more than your accounts hold** (#87), today's bills don't come out of today (#74), and bills not paid yet come off it and the month-end forecast
- **New versions:** pull down on Updates to check, a banner while you use the app, a notification when you don't, and installing from inside the app in the `-ai` APK
- **New here:** the first time you open each main page, a short sheet says what it is, what it can do and how, with each page step by step, with pictures, in Help & features

**Everything new since 1.10.1**

- Search Activity with filters like "food >500 last month", and pick several accounts and categories at once
- Detected payments: the newest five on Home, See all for every one, and Add all with one Undo
- Privacy mode hides the big totals and stays hidden after the app closes (#73); Display size Large, Standard or Small, and exact amounts with cents (#88)
- Fits every phone: on a narrow screen the app is drawn a little smaller so the layout holds, and the phone's font size is followed up to 1.3x
- Carrying over a budget has a ceiling: a month takes in at most its own plan, so a mistyped budget can't flood the months after. Left on Plan and Budget is never more than your accounts hold
- A year's statement counts each month's budget once, and leaves out spending from accounts kept out of the budget
- Money owed: bills paid later and income still to come in say To pay or To receive, settled with Paid or Received, and an account's "How this balance adds up" ends at its balance
- The assistant draws charts, makes PDF, CSV, Excel and Word files, can open any page, and has guardrails: amounts far over usual and dates ahead are flagged before you confirm, and each delete takes its own tap
- With App lock on, unlocking returns to where you were, and Block screenshots can be turned off
- The add screen comes back as you left it if Android closes the app in the background
- Share entries with a friend's Leftovers; app icon shortcuts; no-spend days on the calendar
- Bank messages in more countries, currencies and languages; a note before asking for SMS access says what's read and kept; a privacy policy (PRIVACY.md)
- Opening a tab from Help or the assistant works like tapping it, so back and the tab bar behave as usual
- Fixed: carry-over with a payday start, changing a budget no longer changes what past months carried, long amounts no longer cut off, and a bill paid early several times shows the right next charge

## 1.11.0-rc16

A small update to 1.11.0-rc15. It installs over 1.10.1 or an earlier pre-release and keeps your data. **Please help test it** ([#90](https://github.com/saisaharsh3/Leftovers/issues/90)).

- A sum on the keypad with no total says why, "too big for one amount" or "can't divide by 0", instead of showing a dash
- With App lock on, **Block screenshots** can now be turned off: screenshots work, and Recent apps still hides your balances on Android 13 and later

Everything else is as in 1.11.0-rc15 and the pre-releases below.

## 1.11.0-rc15

A small update to 1.11.0-rc14. It installs over 1.10.1 or an earlier pre-release and keeps your data. **Please help test it** ([#90](https://github.com/saisaharsh3/Leftovers/issues/90)).

- **Sums on the keypad are pieces you can touch**: tap any number in a sum to change it, and the total follows as you type. Tap an operator to switch it between + − × ÷
- Numbers and operators glide into place, the total rolls digit by digit, and pressing = drops the sum into the amount
- A long sum shows two lines and melts away softly at the edges, without crowding the screen
- A sum that comes to less than nothing says so, instead of showing ₹0
- Rolling numbers across the app blur slightly as they move

Everything else is as in 1.11.0-rc14 and the pre-releases below.

## 1.11.0-rc14

A small update to 1.11.0-rc13. It installs over 1.10.1 or an earlier pre-release and keeps your data. **Please help test it** ([#90](https://github.com/saisaharsh3/Leftovers/issues/90)).

- **Highlights** keeps its shapes with larger text: the price pills grow to fit, each date on the subscriptions timeline stays on one line, and the close button is a clean solid circle
- A money-owed link with an impossible amount leaves that line out instead of upsetting your totals
- A backup file edited to ask for endless password work no longer freezes the import

Everything else is as in 1.11.0-rc13 and the pre-releases below.

## 1.11.0-rc13

A small update to 1.11.0-rc12. It installs over 1.10.1 or an earlier pre-release and keeps your data. **Please help test it** ([#90](https://github.com/saisaharsh3/Leftovers/issues/90)).

- **New versions are told about on the phone too**: a notification once for each new version opens Updates to download and install it. Opening Updates clears it along with the bell's dot
- Coming back to the app looks for a new version, so the bell's dot shows without pulling down Home
- **Highlights** opens by itself after an update that adds new sections to it
- Updates opens without a stutter
- The dials tick on every phone as each mark passes, with a crisp tick where the phone supports it
- Settings search finds every setting, such as Haptic feedback, Sounds and Reset app, and words like vibration, mute or blur

Everything else is as in 1.11.0-rc12, 1.11.0-rc11 and 1.11.0-rc10 below.

## 1.11.0-rc12

A small update to 1.11.0-rc11. It installs over 1.10.1 or an earlier pre-release and keeps your data. **Please help test it** ([#90](https://github.com/saisaharsh3/Leftovers/issues/90)).

- **Highlights** has three new sections: subscriptions every 28 days or every 2 years, the amount dial, and sound and feel. Open it from Notices
- Find a category, the search beside Category, is listed among the smaller changes

Everything else is as in 1.11.0-rc11 and 1.11.0-rc10 below.

## 1.11.0-rc11

A quick fix for 1.11.0-rc10. It installs over 1.10.1 or an earlier pre-release and keeps your data. **Please help test it** ([#90](https://github.com/saisaharsh3/Leftovers/issues/90)).

- **A flicked dial rolls on:** flick the amount dial (or any dial) and it spins on fast, then slows gradually to rest. In rc10 it stopped as soon as the finger let go. Grab it mid-roll to stop it there

Everything else is as in 1.11.0-rc10 below: subscriptions every so many days, weeks, months or years, sounds, haptic feedback levels and more.

## 1.11.0-rc10

A new pre-release before 1.11.0, with sounds, subscriptions every few days or weeks, and the dial made smoother. It installs over 1.10.1 or an earlier pre-release and keeps your data. **Please help test it** ([#90](https://github.com/saisaharsh3/Leftovers/issues/90)).

- **Subscriptions every so many days, weeks, months or years** (#89, #91): a 28-day recharge, a gym every 4 weeks, weekly, every 3 months, every 2 years. Repeats picks Days, Weeks, Months or Years, each on its own dial. Each charge falls on its own date, so a month can have two or none, and the monthly total counts what it costs on average (₹299 every 28 days is about ₹325 a month). Choose the next charge as today, tomorrow or another day
- **Sounds for every control:** a soft tap for buttons, a click for each key, a tick as dials and wheels turn, a pop when something is chosen, a chime when saved. Recorded sounds by Kenney (CC0). Only with the ringer on; Settings has Sounds (Quiet, Normal, Loud)
- **Haptic feedback** in Settings: off, or Low, Medium and High
- **The dial:** it follows a typed amount and ticks as it glides; a flick rolls on and slows; holding − or + keeps stepping, faster the longer it's held
- **A search beside Category** turns the wheel to the first name that matches
- Choices and rows of chips sit in the middle

### What to test

1. **Subscriptions every few days or weeks** (#89, #91): add one every 28 days or every 2 weeks. Do the calendar, the next charge and the monthly total look right? Does it log itself on its day?
2. **Sounds and haptics:** with the ringer on, do the sounds feel right, not too loud or too many? Try Quiet, Normal and Loud, and Haptic feedback Low, Medium and High
3. **The dial:** type an amount, flick, and hold − or +. Is it smooth?
4. **Everyday use**, and everything from earlier pre-releases: see [#90](https://github.com/saisaharsh3/Leftovers/issues/90).

Found something? [Open an issue](https://github.com/saisaharsh3/Leftovers/issues/new) with your phone, Android version and what you did. If everything works, a comment on #90 saying so helps just as much.

## 1.11.0-rc9

A new pre-release before 1.11.0, with a new look for every pop-up. It installs over 1.10.1 or an earlier pre-release and keeps your data. **Please help test it** ([#90](https://github.com/saisaharsh3/Leftovers/issues/90)).

- **Pop-ups float:** each rises as a rounded card instead of sliding up from the bottom edge
- **Amounts on a dial:** the number large, over a ruler you drag or flick, with − and + to nudge it. What a mark is worth grows with the amount (₹10 at first, then ₹100, ₹500, ₹5,000 and more), so one drag reaches lakhs, and every stop is a round number. Tap the number to type it
- **Months on a dial** for how long a goal takes and a subscription's custom interval
- **Accounts as cards** with their balances, wherever money comes from or goes
- **Categories on a wheel** that holds any number: swipe it, and the one in the middle is chosen
- **Choices slide:** the chosen one moves under a pill; a list too long to fit becomes a wheel
- A light tick you feel as each mark, category or choice passes
- Activity's filters use the cards and the wheel, each with All first
- An envelope budget kept in one account is limited by that account's balance, and its spending from there counts even when the account is left out of Safe to spend (#87). Plan and Budgets show the same daily figure as Home
- An entry that was really money moved between accounts can be changed into a transfer when you edit it

### What to test

1. **Pop-ups:** open a few (a subscription, a savings goal, Money owed, a budget, Activity's filters). Do they open and close smoothly?
2. **The amount dial:** drag it, flick it, use − and +, and type an amount. Does it land on round numbers and reach big amounts quickly?
3. **Feel:** on your phone, do you feel a light tick as the dial, the wheel and the choices move?
4. **The category wheel:** with many categories, is it easy to find and pick one?
5. **Envelopes** (#87): an envelope kept in one account shouldn't offer more than that account holds.
6. **Edit an entry into a transfer:** edit a plain entry, choose Transfer, save. Are both balances right?
7. **Everyday use**, and everything from earlier pre-releases: see [#90](https://github.com/saisaharsh3/Leftovers/issues/90).

Found something? [Open an issue](https://github.com/saisaharsh3/Leftovers/issues/new) with your phone, Android version and what you did. If everything works, a comment on #90 saying so helps just as much.

## 1.11.0-rc8

The last pre-release before 1.11.0. It installs over 1.10.1 or an earlier pre-release and keeps your data. **Please help test it**: if nothing serious turns up, this becomes 1.11.0.

- Updates install from inside the app: in the APK ending `-ai` and in Leftovers Dev, Updates downloads the new version and hands it to Android to confirm. No more trips to GitHub. If you're on a pre-release, you're told about the next one too
- The Updates page is redrawn: a contour map tinted by how things stand, when it last checked, and this version's links at the bottom
- The assistant can open any page: Help, a month's recap, payments found in messages, adding income, a transfer, or one entry, goal or subscription
- Opening Home, Activity, Insights or Plan from the assistant works like tapping the tab, so back and the tab bar behave as usual
- Guardrails for the assistant, checked by the app itself: amounts far over what you usually log and dates ahead are flagged before you confirm, each delete takes its own tap (at most 5 a message), and it never leaves the chat while changes wait. A Guardrails line at the top of every chat says what it can and can't do

### What to test

1. **Update from inside the app** (the `-ai` APK or Leftovers Dev): Settings → Updates → Download and install. Allow Leftovers to install apps when asked, then confirm. Does it update, and is all your data still there?
2. **The Updates page**: does it look right in both dark and light themes, and when there's no update?
3. **Opening pages from the assistant**: ask it to "open plan", "take me to goals", "show last month's recap" or "open my Netflix subscription". After it opens, do back and the tab bar work as normal?
4. **Guardrails**: ask it to add an unusually large amount (an extra zero) or something dated next week: is it flagged on the card? Ask it to delete a few entries: does Confirm all leave the deletes for a tap each?
5. **The Guardrails line**: tap it to open and close it. Is it clear, and does it match your AI settings (read-only, notes, on this phone)?
6. **Everyday use**: add, edit and delete entries, check Home's numbers and Insights, as you normally would.

Found something? [Open an issue](https://github.com/saisaharsh3/Leftovers/issues/new) with your phone, Android version and what you did. If everything works, a comment saying so helps just as much.

## 1.11.0-rc7

The latest pre-release before 1.11.0. It installs over 1.10.1 or an earlier pre-release and keeps your data.

- Financial health judges a month still going by where it's heading: half the budget gone in the first days no longer shows as Great
- Ask the assistant to open a page (open subscriptions, take me to goals) and it goes straight there
- Activity loads 100 entries at a time and more as you scroll, so All time stays smooth
- How often a subscription repeats is a row of chips, easier to tap

## 1.11.0-rc6

The latest pre-release before 1.11.0. It installs over 1.10.1 or an earlier pre-release and keeps your data.

- Subscriptions can repeat on a custom interval: every N months or every N years, for bi-monthly, 15-month and multi-year plans (#89)

## 1.11.0-rc5

The latest pre-release before 1.11.0. It installs over 1.10.1 or an earlier pre-release and keeps your data.

- Paid a bill early: choose whether it stays on its usual day next time, or moves to the day you paid from now on (#85)

## 1.11.0-rc4

The latest pre-release before 1.11.0. It installs over 1.10.1 or an earlier pre-release and keeps your data.

- With App lock on, unlocking goes back to the screen you were on, an entry half typed included, instead of Home

## 1.11.0-rc3

The latest pre-release before 1.11.0. It installs over 1.10.1 or an earlier pre-release and keeps your data.

- The add screen comes back as you left it when Android closes the app in the background: Spending, Income or Transfer, the amount, note, day, accounts, category and Repeat

## 1.11.0-rc2

A second pre-release before 1.11.0, with fixes from trying rc1. It installs over rc1 or 1.10.1 and keeps your data.

- The Transfer page fits above the dates on any phone: nothing hidden or cut off at the edge
- The swap button between From and To stays in place, whatever the accounts are called
- Swiping between Spending, Income and Transfer works again
- Sliding across Insights' bar charts shows a line at the bar you're on
- The monthly recap button is back at the top of Insights
- The Calendar card's line no longer loses its first letter

## 1.11.0-rc1

A pre-release before 1.11.0: transfers made easy, Insights, a shopping list and a lot more. It installs over 1.10.1 and keeps your data.

**The big ones**

- **Transfers have their own page** (#52, #83): Spending | Income | Transfer on the add screen, with swap, both balances before and after, Pay off, All of it, and recent transfers to do again. Every Transfer button opens it, and saved transfers are changed and deleted there too
- **Repeating transfers:** every month on their day, caught up on missed months, stopped from Accounts
- **Transfers between currencies** keep what the bank really gave, so a dollar account's balance doesn't drift with the rate
- **Insights redesigned:** balance over time (#72), money in and out, any period, account or category, and a financial health score (#73)
- **A shopping list** with prices, aisles and a spend limit, added to your spending in one go
- **Add from a bank message:** share one into Leftovers or paste it on the add screen (#76)
- **Safe to spend is never more than your accounts hold** (#87), today's bills don't come out of today (#74), and a bill can be paid early (#85)
- **Privacy mode** hides the big totals, and stays hidden after the app closes (#73)
- **Display size:** Large, Standard or Small, and exact amounts with cents (#88)

**Everything new since 1.10.1**

- Keypad sums (+ − × ÷ =) on the add screen (#79), and long-press the amount to paste a number or a bank message
- Search Activity with filters like "food >500 last month"
- Detected payments: the newest five on Home, See all for every one, and Add all with one Undo
- Share entries with a friend's Leftovers; app icon shortcuts; no-spend days on the calendar
- The assistant draws charts, makes PDF, CSV, Excel and Word files, keeps chats in a side panel and can read the financial health score
- Bank messages in more countries, currencies and languages
- Before asking for SMS access, a note says what's read and kept; a privacy policy (PRIVACY.md)
- The widget shows the new daily limit when that's on
- Choosing an account shows balances, with a search when there are many
- Fixed: carry-over with a payday start, changing a budget no longer changes what past months carried, long amounts no longer cut off, and a bill paid early several times shows the right next charge

## 1.10.1

Plan ahead, split fairly. It installs over 1.10.0 and keeps your data.

**The big ones**

- **Schedule a payment for a later day** (#68): pick a day after today when adding an entry, and it's set aside from Safe to spend until then and added by itself on its day
- **Taking someone off a split bill keeps its total:** their share is shared out between you and the others, or added to yours
- **Choose how friends pay you back:** UPI, a payment link or your bank details first, with the others there for anyone who doesn't use it
- **PayPal and Monzo links** open with the amount already filled in

**Everything new since 1.10.0**

- Adding an entry on a later day schedules it (#68): it shows under Upcoming on Home, is set aside from Safe to spend until its day, and is added by itself then. Its card has Add it now and Cancel it
- Marking a bill paid by hand: Another day opens a calendar, up to today
- Paid on a due bill settles it as it is, today, with Undo; the rest of the row opens the sheet to change it first (#64)
- Taking a person off a split bill (Money owed, Home or the entry) asks: Share it out between you and the others who still owe, or I'll pay it. The bill keeps its total, so reminders say the right amount and head count
- Opening a friend's split: only what you owe, or your share in your spending too, on its day and in a category you pick. Your balance changes once, when you pay them back
- Getting paid: Ask to be paid by chooses which way friends see first (UPI, payment link or bank); reminders list them in the same order
- Payment links: any secure link works (PayPal, Revolut, Wise, Monzo, Venmo, Cash App...), and PayPal and Monzo open with the amount filled in
- Total balance updates as soon as an entry is added (#67): an entry saved before the add screen had chosen its account, or with a deleted default account, had no account
- Budget dates are picked on a month calendar, like Activity's (#61)
- Imports read an amount like 198,3 as 198.30, not 1983 (#62)
- Money owed links open the app that sent them: from the real app, the real app, even with Leftovers Dev installed

## 1.10.0

Paid back, paid on time, made yours. It installs over 1.9.0 and keeps your data.

**The big ones**

- **Friends paying you back** are recognised in bank texts and settled in Money owed, not counted as income
- **Getting paid:** your UPI ID, a payment link or bank details in reminders, so a friend pays you back in one tap
- **Group splits:** one message to the group, where each taps their own name to pay you or add it to their Leftovers
- **Subscriptions that wait for their payment:** logged when the bank text comes, on that day and for that amount; late payments move the entry instead of adding a second
- **Bank balances from SMS**, shown next to each account, with Match
- **Budgets:** the new daily limit after a big day, the budget's own spending on its screen, envelope budgets by #tag, and budgets of any length
- **The AI assistant:** saved chats, the whole chat kept when you switch AI, files to ask about, and the phone's own AI in the GitHub release's `-ai.apk`
- **Settings arranged like your phone's**, with a search
- **Make it yours:** your own photo under liquid or frosted glass, an accent colour, your own icons, and categories you can hide

**Everything new since 1.9.0**

- An entry's card fits any amount: long details show four lines with More, a bill shared with many people shows four with Show all, which opens the list to scroll in place, and Delete and Edit stay in reach
- Getting paid: the payment link and bank details are one row
- Reminders can leave out the link (Settings → Getting paid → Add app link, on unless turned off): then just the message is sent
- Highlights is a full page to scroll through, once after updating and any time from Updates: each big change on a screen of its own, with a glimpse of how it looks, in your own currency
- Details on an entry (#62): the note is its name, and details hold the rest (who it was with, a statement's purpose line). They show when it's opened, not in lists; search finds them, and CSV export and backups keep them
- Import reads a statement's purpose or reference column into details, and when the payee is a payment company (SumUp, PayPal, Stripe, DZ Bank...), names the entry after the shop in it. German statements' columns (Buchungstag, Betrag, Empfänger, Verwendungszweck) are read too
- The Budget screen lists what's been spent in it (an envelope's own entries), with See all opening Activity on just those (#61)
- Over today's allowance, Home can show the new daily limit for the days left instead of how much over: Budget → tap the budget → Over today, show the new daily limit (#61)
- Budgets of any length are set with a tap: 6, 8 or 12 weeks, or a day longer or shorter, instead of typing (#61)
- Subscriptions can wait for their payment (#64): instead of being logged on a fixed day, one is logged when its bank text or payment notification comes, on that day and for that amount (✓ on Home, or by itself with small payments added automatically). No message, as with cash? It shows under Due on Home, to mark paid with the real amount and day, or skip
- A subscription's real payment on another day (the salary set for the 29th arriving on the 1st, the gym paid on the 30th instead of the 15th) moves the entry already logged instead of adding a second one; and one already paid within a week of its day, at about its amount, isn't logged again
- The account picker's buttons fit with larger text sizes
- The phone's own AI answers better: each question offers it only the tools that fit (a small model picks well from eight, not from thirty), results come as plain lines, with a worked example and a reminder to answer only from what it looked up
- The assistant's chat moves: messages grow in from their side on a spring, Send turns into Stop, the waiting dots bounce, and the starter questions arrive one by one
- Try again, when a question fails; and after Stop or an error the AI still has the whole chat, instead of starting afresh
- Hold a reply to copy it
- The AI's replies are glass again on the app's own backgrounds, not near-black (#41); over a photo they stay darker, to read
- The assistant describes money owed to the AI in plain words, so it no longer reads a split share or a payback the wrong way round
- Settings: Back from a search result returns to the results
- The assistant keeps your chats on the phone to come back to (History, at the top), and switching to another AI keeps the chat: the new one sees the whole conversation (the phone's own AI, as much as it can hold), and so does a saved chat opened again. Keep chats on this phone can be turned off, which deletes them
- Attach a file in the assistant: a CSV, Excel sheet, PDF or text file, read on the phone with personal numbers hidden, to ask about or add from (each change still waits for Apply)
- Getting paid (Settings → Getting paid): your UPI ID, or for friends where UPI isn't used, a payment link (PayPal.me, Revolut, Wise...) or bank details. Reminders from Money owed carry them, and the link's page and a friend's Leftovers turn them into "Pay ₹750 with UPI", which opens their UPI app with the amount in. Only what you add is shared, only with the people you remind, and never a PIN
- Share a group split: the share button on a bill split with people sends one message to the group with each person's share; each taps their own name to see it, pay you, or add it to their Leftovers
- Reminders for a share of a group bill say so: "your share of Dinner is ₹750 (a ₹3,000 bill split 4 ways)"
- A clearer link preview when a reminder is shared, with its own picture and title
- A setting opened from the search no longer stays green after it's lit up
- The account picker's buttons stay on one line with larger text sizes
- The phone's own AI in the regular app: each GitHub release has a second download, ending in -ai.apk, with it built in (the same app, so either installs over the other). F-Droid's version can't include Google's library, so its AI settings show where to get it
- Add small payments automatically (Settings → Payment detection): spending from bank SMS up to an amount you choose goes straight in, under the category that place had last time. Bigger ones, money coming in, and anything that may be paying someone back still wait on Home
- Settings is organised like a phone's: a search at the top finds any setting by name or a word for it, and the categories (Appearance, Security, Reminders & alerts, Payment detection, AI assistant, General, Backup & data, Sync, About) each open a page of their own, sliding in and back out
- A friend paying you back is recognised: a detected payment from someone who owes you (or to someone you owe) says "Priya paying you back?", and one tap settles it in Money owed instead of counting it as income. Names match however the bank writes them: "Ravi" saved, "Mr. RAVI KUMAR SHARMA", "Ravi K" or a UPI ID in the message; two different people never match, and when two could, the amount decides
- The same on the add screen: typing a repayment as income offers to record it in Money owed instead
- Bank balances from SMS (#59): when a bank message reports the balance ("Avl Bal Rs.12,000"), the account shows it next to its own, and offers to match it when they differ. Only the number is kept, never the message
- The Accounts list shows balances as they change, not as they were when it opened
- Help & features is the first thing in Settings, where someone new finds it
- Tab names in the bar are never shown cut off as the selected one changes
- Activity no longer flashes "No entries" or a stray ₹ in its total while it opens
- Help: after Open took you to a tab, the other tabs work as usual (Home couldn't be reached, it showed that tab again)
- Activity remembers By month or All time, the way you left it (#41)
- No thin bright outline around the screen when a pop-up or sheet opens: the glass behind no longer draws an edge, and a sheet catches the light only along its rounded top (#58)
- Envelope budgets by #tag: a switch on the add screen counts an entry in the envelope, so there's no tag to type, and the envelope's tag isn't shown on every row (#57)
- Add an entry straight from the Budget screen with its + button; with an envelope budget, it already counts in it (#57)
- A money-owed link from a friend opens straight in Leftovers when you have it; without it, the page shows what was sent and how to get Leftovers
- Opening an entry, a sheet or a pop-up is smoother: the screen behind is blurred at a sixth of its size and drawn back up, far less work on every frame, and it looks the same
- Home: what scrolls under the clock is frosted, so the two never run into each other
- Home: Recent shows each split bill as one row; where its money went is on its card and in Activity
- Move money straight from Home: the ⇄ button on the Total balance card
- Settings is a tap away on Insights and Plan too, not only on Home
- The buttons on the add screen say what they do: Repeat, Split, Lent, Photo
- Insights shows "% of budget" only when your budget month is the calendar month, so it never disagrees with Plan
- A detected payment isn't filed under a category you've hidden
- Budget plan: with a budget month that starts mid-month, it names the dates of the month you're in now (it named one that hadn't started)
- Removing your budget asks first
- Send money owed to a friend who also uses Leftovers: Remind now adds a link to the message, and tapping it adds what they owe to their own Money owed, the other way round and never twice. The amounts are in the link itself; nothing goes through a server
- Tap a transfer in Activity for its card, to change or delete it (with Undo)
- Insights: a line about something going down has an arrow pointing down
- Hide a category you no longer use: it's not offered when adding, and keeps its entries and history. A category in use can't be deleted, but can be hidden instead
- With many categories, All on the add screen shows them in a grid with a search
- An income category's switch is labelled now (Add to the month's budget), in the category's settings
- Help: Open on a setting goes to that setting and lights it up
- "Spending" everywhere for money going out, instead of a mix with "Expense"
- Transfers between your accounts show in Activity on their day, neutral and left out of Spent and Income; with one account picked, the ones in and out of it, signed
- A transfer can be dated earlier than today, for catching up; the AI assistant can date one too
- Deleting a lent or borrowed entry asks first, as it can't be undone
- Help & features: Open on Home, Activity, Insights or Plan opens it, and going back always returns to Help
- Automatic backups keep the last ones you chose: each has the time in its name, so a second backup the same day no longer replaces the first
- With a photo background, choose liquid or frosted glass (Settings → Appearance): frosted is lighter, for smooth scrolling on any phone; switching to liquid says what it costs first
- With a photo background, buttons and fields inside pop-ups and sheets are frosted like the pop-up, not windows onto the photo
- Your own icons: make one from any picture (a shop's logo, say) for a category, account or goal, framed with a drag and a pinch. They're kept on your phone to use again, go into backups, and a long press deletes one
- Festival greetings and the Sunday note come with notifications, without switches of their own
- The AI assistant's replies are glass like the cards, tinted enough to read over any photo
- Bank statement PDFs that print the currency against the amount ("+ PKR1,000.00", "- Rs.250") import, from banks in Pakistan, Bangladesh, Sri Lanka and elsewhere
- Checking for new versions: on opening, at most every three hours (GitHub limits how often), and when it can't check, it says why
- Your background photo is kept: its swatch shows it, so going to Aurora and back needs no new pick
- Updates has its own artwork behind the version, like a phone's update page, with a glass card, a bright Highlights button and Check again at the top
- With a photo background: Activity's cards are glass too, bars are nearly clear, scrolling is smoother (no blur on every card), Pure black and turning glass off are hidden, Blur and dimming have a Reset, and a text colour that fights the photo says so
- The bell opens Updates, laid out like a phone's software update page: the version large, and a glass card saying whether it's up to date, with Highlights and the update notes (or Download when a new version is out)
- AI assistant settings: how to check whether your phone has the AI built in, step by step
- Choose the app's background: the glow in Aurora, Ocean, Sunset, Forest or Rose, plain, or a photo of your own, shown in its own colours, with how soft and how dimmed it is up to you. Over a photo, cards are liquid glass that bends the picture at their edges (Android 13 and newer; frosted glass before that), like Apple's clear Liquid Glass, the same in light and dark. The text over a photo is white or black, picked by how bright the photo is or chosen yourself; only the text changes. Settings → Appearance
- Choose an accent colour for buttons, switches and highlights; on the light theme it's deepened so text in it stays readable. Settings → Appearance
- Festival greetings: on the main festivals where you live (worked out on the phone from your currency), Home says so ("Happy Diwali 🪔") and a notification comes that morning
- A note on your week: Sunday evenings, a short note when there's something to say, such as spending down on last week, a category that changed, or no-spend days
- The AI assistant answers "how do I…" and "where is…" from the same guide, with the path to each feature
- On this phone: right after the app opens, it waits for Android to start its AI ("Starting the phone's AI…") instead of saying it isn't ready, and starts it as soon as the assistant opens
- New versions show on the bell, with its red dot, after pulling down on Home, and in Leftovers Dev whenever the app opens or Notices is opened
- The AI assistant has its own icon, a chat bubble with a robot face, so it reads as AI
- AI assistant settings: the connected AI with Test beside it, one-tap Switch to, and Disconnect as quiet red text
- A long amount at the top of Home shrinks to fit instead of running off the screen
- Accounts can be put in any order: tap Reorder in Accounts and drag them by finger. There are more icons to choose for one, too (#47)
- Envelope budgets: a Dates budget can count only the entries chosen for it, those with a #tag like #trip and/or from one account, so rent and other spending in the same dates leave it be, in Safe to spend, the bars and the alerts too (#42)
- The budget's spent figures leave out accounts kept out of the budget, as Safe to spend already did (#33)
- Budget plan: Weeks, one amount for every week, two weeks, four weeks or any number of days, from a payday you choose, for people paid weekly or every two weeks; each period starts fresh (#45)
- Backups that failed with "can no longer open that folder" after choosing it again: the app now keeps the folder for good, clears out folders it no longer uses so Android doesn't refuse, says so when Android still won't keep one, and turning Sync off no longer takes away a folder backups use too (#41)
- Block screenshots, in Settings → Security, for a blank preview in Recents and no screenshots, without turning on App lock (#44)
- The month heading is a month on its own in every language: "Ноябрь 2026" in Russian, not "ноября 2026" (#44)
- A settled lent or borrowed entry shows what it was, when it was lent and paid back, the account, whether it came from a split bill, and when it was added
- Importing statements from payment apps like PhonePe, Paytm and Google Pay: amounts come from the columns that hold amounts, not the card or account used ("Paid by XX1234" was read as an amount), PDFs that print each payment as a block are read, transfers between your own accounts are kept out, and the note is who was paid
- Two real payments alike in one file, ₹80 at the same shop twice in a day, are both imported; only entries already in the app are skipped as duplicates
- An import can be undone right after it, and Settings → Import entries lists recent imports, each with a Remove that moves its entries to Deleted entries, so an import that came in wrong can be taken back
- A subscription already logged by hand or from its SMS isn't logged again, and its SMS isn't suggested once the app has logged it
- Pulling down on Home waits 4 seconds at most for email, sync and updates; the rest finishes in the background
- Dragging an account lifts a solid row, without a light outline
- Activity search: typing fast no longer loses letters, several words find entries with all of them in any order ("rent 18000", "sam lunch"), account names are searched too, and a #tag filter stays on while searching
- The PDF statement has a Money owed section: what was lent, borrowed and paid back in the month or year, as lending isn't spending and wasn't in it before; names only when notes are included
- Reading bank SMS and emails: the amount paid, not the balance or card limit printed before it ("Avl Bal Rs.12,000 after debit of Rs.500" is ₹500); "transaction of", "payment of", "charged", "transferred" and "UPI txn" are understood; offers aren't suggested; autopay names who it's for; and receipts take the Total paid, not the Subtotal or Item total
- bKash messages from Bangladesh are read: Send Money, Cash Out, Payment and money received, in Tk (#51)
- Dev builds: the AI Android already keeps on 68 phones and tablets (Gemini Nano: Pixel 9, 10 and 11, Galaxy S26 and the latest Folds and Flips, OnePlus 13 and 15, recent Xiaomi, POCO, OPPO, vivo, iQOO, realme, Honor, Motorola, Sony, Sharp and Lenovo models; the full list is in the AI assistant's settings), with no key and nothing leaving the phone. Pick "On this phone" in the AI assistant to ask questions and add or edit entries (each still waits for Apply); it also sums up a month in Insights, picks a category for a payment to somewhere new, and reads bank SMS and emails the rules can't. Release and F-Droid builds don't include it, as it needs Google's closed library
- On this phone reads photos of bills too (the camera button and photos in the chat), on phones whose built-in AI can see images
- AI assistant: each AI keeps its own key, so switching to On this phone and back to Gemini or Claude needs no key typed again, with one-tap Switch buttons in its settings
- AI assistant: it can make a PDF statement of a month or year, export entries to CSV, and create savings goals, from the chat
- The assistant no longer keeps showing its dots after an instant answer

## 1.9.0

- Home screen widgets come in Glass, Dark or Light (Settings → Appearance), and fit any size they're made: one row high, each keeps what matters
- Pop-ups are clearer liquid glass: the screen behind shows through
- The Left this month widget in 50/30/20 shows Needs, Wants and Savings side by side, so they fit its size
- Money owed: lent or borrowed can be saved without an amount, as a reminder (a laptop a friend is sending, say): it shows as amount pending and counts nowhere until it's filled in (#36)
- 50/30/20: an option to pick Needs, Wants or Savings first when adding an expense, then one of its categories; off,
  all categories stay in one row (#39)
- 50/30/20: the Left this month widget shows Needs, Wants and Savings, each with how much of its part is used (#39)
- 50/30/20 with no income set or logged splits the budget instead of reading "of ₹0" (#39)
- Pulling down on Home also looks for a new version, when Tell me about new versions is on
- Money owed: an entry can be paid back on its own, with Received (money lent) or Paid back (borrowed) in its editor, and the money goes back through its account
- After an update, what's new pops up once. The bell on Home opens Notices: what's new, and a newer version when there is one
- The AI assistant adds a split bill as one entry, with people's shares in Money owed and parts in other categories, and a bill photo across several categories becomes one split bill
- Money owed: Remind is a bell button, so the amount owed keeps to one line
- Bottom sheets are liquid glass like the tab bar and pop-ups (Android 13 and newer), and open on the app's own screen: they slide up over a lightly blurred screen, close with a tap outside, Back or a drag down, and move up above the keyboard
- Split: the keyboard's done key adds the part, then the keyboard closes and the list shows it
- Budget plan: Dates, one amount for days you choose, like two weeks or a trip, as well as monthly and yearly (#34)
- 50/30/20, an optional budget mode: needs, wants and savings as shares of your income, with each spending
  category in one (tap to move it in Categories) and three bars in Budget (#39)
- A split bill shows as one entry with its parts under it, and its total (#36). With splits shown separately, each entry still says it's split, and the bill's whole amount
- A split bill shows where its money went: a thin bar of the whole amount, white for your share, a clear colour for each part and a green for each person who owes you (an outline and a ✓ once they've paid back), with a pill for each piece to tap
- When the budget is used up, Home counts the bills still due apart from what's spent
- Check for a new version in Leftovers Dev looks for a newer Dev build, not a release
- Every Dev build has its own number (1.8.2-dev.57) and is kept as its own download for a while, so you can go
  back to an earlier one: any Dev build installs over any other, keeping your Dev data
- Automatic backups no longer stop without a word: one that's due is also made when the app opens (some phones,
  like HyperOS and MIUI, never run an app's background work), Settings says why the last one failed, there's Back
  up now, and "keep 1 file" removes older ones even when a cloud folder renamed a copy (#35)
- Editing an entry can split it, or turn it into money lent or borrowed, like adding one (#36)
- An account can be left out of Safe to spend and the budget, or out of the All accounts balance (#33)
- The budget month can start on any day from the 1st to the 28th, payday to payday (#34)
- Recurring income can be interest: a yearly rate on an account's balance, worked out on the balance each time
  it's logged (#32)
- An account in its own currency needs its rate before it's saved. Get today's rate fills it in, and Keep rates
  up to date fetches it daily (off unless you turn it on) (#30)
- Payment apps: the apps being read are on top, and others can be hidden from the list, with Show hidden apps to
  bring them back (#17)
- Savings goals can link up to four shops, Amazon and Flipkart for example; Check prices looks at each and marks
  the cheapest

## 1.8.2

- Pop-ups open on the app's own screen instead of in a window of their own. On some phones the app under such a
  window stopped redrawing until the next touch, so a tapped card stayed behind its pop-up, vanished after it
  closed, or showed an account's numbers only after a touch (#27)
- "Safe to spend ₹0 · ₹0 of ₹0" once the month's budget is used up now says "Over this month's budget" and by how
  much, on Home and in the widget
- Sheets and dialogs are nearly solid, so their text is readable on phones that don't blur behind them, and the
  date picker's year list no longer shows the days through it (#27)
- Extra income adds to the budget is now a switch in the budget plan, off unless you turn it on, so side income
  can go to savings (#26). Turn it on to keep the old behaviour; the per-category switches still choose which income
- Every currency can be chosen, the Ghana cedi among them (#28)
- Activity: By month or All time, to see an account's whole history at once (#29)
- An account can have its own currency: its entries are entered and shown in it, and totals, budgets and charts
  count them converted at the rate you set for the account (#30)
- Tags have their own row in the note box, with suggestions, and show beside the note instead of inside it (#31)
- Settings → Tell me about new versions (off unless turned on) and Check for a new version
- The glass of pop-ups is frostier inside, so what's behind doesn't show through their text

## 1.8.1

- Pull down on Home to check for new payment emails, log subscriptions that have come due and sync with your
  other phones right away; it says what it found
- Pop-up cards (an entry, the balance, Money owed, subscriptions) are liquid glass like the tab bar on Android 13
  and newer, bending the screen behind them at their edges
- Home leads with Safe to spend today, large and on the background instead of in a card, and the total balance
  card holds the month's spending and income under it
- Sync between your devices, with no account: Settings → Sync. Use a folder that Syncthing or Nextcloud's app keeps
  the same on each phone, or your own WebDAV server (Nextcloud, ownCloud and others). Each phone merges in the
  others' entries when the app opens, every few hours and on Sync now; entries deleted or changed on one phone are
  removed on the others (into Deleted entries, so they can be brought back). Files are encrypted with your backup
  password
- Quick add widget: log ₹50, ₹100, ₹200 or ₹500 in one tap from the home screen, with Undo. It shows what you've
  spent today, switches category with a tap, and fits its size: a taller widget gets bigger buttons and an
  Other amount button
- Money owed: Remind sends someone who owes you a friendly message through WhatsApp, SMS or any app
- A detected payment to a place you've logged before opens under the category you used last time
- Haptic feedback: switches click as they flip, choosing a segment or chip ticks, and saving, deleting, paying back
  and Undo confirm
- If the app closes unexpectedly, it offers to report it on GitHub or by email on the next launch. You see the
  report first, and nothing from your entries is in it
- Settings showed an old version number (1.6.0) at the bottom; it shows the real one now
- Each release is rebuilt from scratch and compared with the published APK, the way F-Droid checks it

## 1.8.0

- The tab bar is liquid glass on Android 13 and newer: what's behind it bends at its rounded edges, with a bright
  rim. With Glass effects off, or on older phones, it's the frosted bar as before
- Importing another app's backup keeps each entry's title and description (joined into its note) and its tags (as
  #tags), and makes any category it had that Leftovers doesn't, with a fitting icon, instead of putting the entries
  under Other. The import screen says which categories are new and shows the spending and income totals before
  anything is added (#21)
- Ivy Wallet backups import their transactions even when most of them are planned payments (#21)
- The AI assistant says why a request was refused, in the service's own words, and tells a wrong key apart from a
  key that isn't allowed to do something. Settings → AI assistant has a Test connection button that sends one
  short message and says whether it worked (#22)
- Settings rows always show their title in full; a long value beside it shortens itself instead
- Import entries also reads other apps' JSON backups and exports, and backups that are a .zip of JSON. Entries keep
  their category and account names, whichever app made the file; picking one under Restore offers its entries (#21)
- Restoring a backup asks whether to keep what's in the app and add the backup's entries, or replace everything.
  Keeping adds only what isn't already here, into the categories, accounts and goals with the same names, and
  leaves your settings as they are
- PDF bank statements can be imported too, password-protected ones included (the password is only used to open
  the file on the phone). Each row's date and amounts are read, and the running balance says which way the money went
- Savings goals can have a product link (Amazon, Flipkart or any shop). Check price reads the price from the shop's
  page when you tap it, to compare with your target or use as the target; nothing is checked in the background
- A lone Upcoming or Saving for card on Home lays out across the row instead of leaving the width empty
- Pay back part of what's owed: Pay back on Money owed (or on someone's card on Home) starts at everything owed;
  change the amount for part of it, and pick the account it went into. What's left stays open, and paying the
  rest settles it (#20)
- Import entries reads Excel files (.xlsx and the older .xls), the HTML ".xls" many banks download, and CSV or
  tab-separated text in UTF-16 as well as UTF-8, from a bank or any other app. Moves between your own accounts
  are left out (#21)
- Picking a statement or another app's export under Restore no longer shows a technical error: it offers to import
  its entries instead (#21)
- On Home, one subscription or one savings goal fills the whole width, and two share it (#18)
- Lent and borrowed money now moves your account balance while it's open: lending takes it out of the account
  it was paid from, borrowing puts it into the account it came into, and marking it settled puts the balance back.
  It still never counts as spending or touches the budget. Entries from before this update have no account, so
  balances don't change until you pick one for them (#19)
- Tapping an entry (on Home, in Activity or Stats) opens a card with its amount, category, account, date and
  photos, to edit it or delete it with Undo
- Tapping the balance on Home opens a card with every account, to switch which one Home shows. Tapping an account
  in Accounts shows its balance, money in and out, and its latest entries
- Pop-up cards grow out of what was tapped and shrink back into it, in the same glass as the other cards. Money
  owed cards show each entry's photos
- Bank messages from Kotak, Bank of Baroda, PNB, Canara, Union Bank, IDFC First, Yes Bank, IndusInd, Federal and
  AU are recognised, plus card spends, ATM withdrawals, EMIs, salary, refunds and interest (#7)
- Tapping a subscription (on Home or in Subscriptions) opens a card with its next charge, yearly cost and start, with
  Edit and Pause or Resume
- Payment apps: choose which apps' notifications are read (Settings → Payment apps), including your bank's own app
  once it has sent you a notification, and pick the account each one's payments go to (#17)
- Money owed on Home is one card with what you're owed and owe, and the people with the biggest balances and what
  their latest entry was for. Tapping someone opens a card with every entry, to edit or mark settled (#18)
- Photos: tapping a photo opens it full size, with pinch to zoom and Remove there; the small thumbnail no longer has
  a cross to hit by mistake. Entries with a photo show a camera icon on Home and in Activity (#18)
- Reading a bill photo also picks the account it was paid from: UPI or bank goes to a bank account, card to a
  card, cash to cash
- If reading a bill photo fails, a short message says why, and tapping it tries again
- Bottom button bars (Add, Save) fade in at the top instead of starting with a hard edge (#11)
- New screenshots in the README and the store listing

## 1.7.1

- App lock locks as soon as you leave the app (or after 30 seconds or 5 minutes, in Settings → Lock options).
  Picking a photo or sharing a file doesn't lock it
- App lock can use its own PIN or password instead of the phone's screen lock, with fingerprint or face as a
  shortcut. Only a salted hash is kept, and after five wrong tries it makes you wait, longer each time

## 1.7.0

- Pure black (AMOLED) in Settings → Appearance: a black background with no glow, for OLED screens (#1)
- AI: on the add screen, attach a bill photo and tap Fill in from this photo; the amount, date, category and note
  are filled in for you to check. The photo is only sent when you tap
- AI: Ask AI about this month on Insights, for what changed against last month and your budget, and what to do
- AI: the assistant now knows Money owed (who owes you, lending, borrowing, settling up) and #tags, and splits a
  shared bill into your share and what others owe
- AI: waits longer before giving up when the AI service is busy
- Activity shows the account chosen on Home however you open it, including from the tab bar (#13)
- Detect payments from payment apps' notifications: FamApp, Google Pay, PhonePe, Paytm, BHIM and CRED (Settings →
  Detect payment apps, then allow notification access). Only those apps are read, offers and reminders are skipped,
  and money sent to you comes in as income. A payment also seen in a bank SMS shows up once
- Statement as a PDF: pick any month or year with the arrows
- Statement as a PDF (Insights → download button): one page for the month shown or the whole year, with income,
  spending, budget, categories, biggest expenses and subscriptions; a year adds each month's totals. Notes are
  left out unless you turn them on, and every entry can be listed on extra pages. Made on the phone, then shared
- Lent or borrowed, right from the add screen: tap the hand button next to Split, pick I lent or I borrowed and
  who it's with: one person or several, each the whole amount, split evenly, or each their own amount. It goes
  to Money owed and stays out of your budget. Back returns to expense or income
- Money owed on Home: a card for each person. Tap one to edit it or mark it settled
- Entries on Money owed end in a chevron, like other rows you can open
- Swipe across the amount to move between Expense and Income
- Safe to spend, Total balance and Money owed cards on Home grow into the page they open, like Saving for does
- Subscriptions: swipe the calendar to see what's charged in the coming months
- Email detection reads FamPay (FamApp) payments
- The add screen works in landscape: the keypad sits on the right and the rest scrolls
- Time format in Settings → Appearance: like the phone, 12-hour or 24-hour
- Notes: the cursor starts at the end of the note, tag suggestions work anywhere in it, and picking one puts
  the cursor after it
- Tags need a letter and must start a word, so "Order #4521" no longer makes a tag
- Tapping an Upcoming card on Home opens that subscription, on its day in the calendar
- With no budget set, Home shows what you spent today instead of "over budget"
- CSV import saves everything in one go: a thousand entries take a couple of seconds instead of about seven
- Rounded amounts round the same way whether spent or a balance, so 12.50 shows 13 in both
- Split with people: when adding an expense, tap Split, pick who's sharing it, and split it equally or type
  each person's amount. Your share is your expense; each person's share goes to Money owed. Splitting across
  categories is in the same sheet, so it's one button
- Import from CSV (Settings → Data): a bank statement or another app's export. Columns are found by name,
  categories are matched by name (others go to Other), and entries already in Leftovers are skipped
- Quick Settings tile: add "Add expense" to your notification panel to open the keypad in one tap
- Year in review: the year as a story, like the monthly recap (Insights → Your 2026 so far)
- Travel mode: tap the currency symbol when adding to spend in another currency at your own rate. It's saved
  in your currency, and the original amount (e.g. AED 45) shows next to it. Rates are remembered, nothing goes online
- Home shows today's date next to the greeting ("Good evening · Sat, 10 Oct")
- Tab switching is back to the slide and fade from before, without the blank moment: a tab opened for the
  first time now shows its content straight away instead of an empty screen while it loads

## 1.6.0

- Detected payments go to the account the message names, by its last digits or by name: "in your HBL A/C",
  "HDFC Bank card". An account named "HBL Bank" also matches "HBL". Test a message shows which account it
  would go to, or what to name one so it matches (#6)
- Fixed an empty Home screen after tapping a back arrow twice quickly, or pressing Esc on a keyboard
- Smoother tab switching: the old tab fades out before the new one fades in, so two screens never show at once (#6)
- Faster start: housekeeping waits until the first screen is up
- The Dev build is now optimized like a release, so testers see the real app's speed (it was a debug build,
  about three times slower to start)

## 1.5.0

- *Glass effects* switch (Settings → Appearance), in dark and light: off gives solid cards without the
  see-through look and lit edges; bars, dialogs and sheets keep their frosted blur
- Light mode cards are now real glass too: a more colourful background shows through, and cards catch
  light at the top with a bright rim
- Money coming in is detected too: bank SMS and emails that say "credited" or "received" show on Home as
  income (in green, with who it's from) and open as an Income entry (#6)
- Email detection no longer brings back payments you already added or dismissed, checks every 15 minutes
  and also whenever you open the app, so you don't need to tap *Check now*
- Activity has no swipe actions any more, so entries can't be edited or deleted by accident; tap an entry
  to edit or delete it (#6)
- Dialogs are real frosted glass: the screen behind blurs and the panel is see-through (Android 12+);
  on phones without window blur they stay solid so text is easy to read. The blur fades in with the dialog (#6)
- The calendar and bottom sheets (keywords, accounts and others) get the same frosted glass
- Screen headers (Activity, Insights, Plan and others) no longer end in a dark band: the frost fades out
  softly, so content blurs gradually as it scrolls under the title (#6)

## 1.4.0

- New entries start on the account Home is showing (or the default account when Home shows all) (#6)
- #tag suggestions while typing a note: type #g and pick #goa (#6)
- Money owed entries can have up to six photos or screenshots, picked several at a time (#6)
- Narrow phones: the tab bar, balance card, Spent card and photo buttons no longer get cut off
- *Include photos in backups* (Settings → Data): receipt and Money owed photos go in the backup (up to 40 MB) (#6)
- SMS and email detection understand other currencies: $, €, £, AED, RM, Rp, kr and more, before or after the number (#6)
- Subscriptions list the next charge first, show five, and keep the rest behind *Show all*
- Tapping a later day in the calendar explains that later days are for repeating entries
- The tab bar and headers look lighter and more like glass
- Fixed SMS and email detection missing payments: bank footers mentioning OTPs or "requested" no longer
  hide a message, SBI amounts without Rs ("debited by 500.0") and card alerts ("Thank you for using…") are
  recognised, merchant names stop before "Refno" or "(UPI Ref…)", and email always looks back two days
- Detected payments name the real payee from UPI details ("UPI/P2A/…/NAME") instead of footer text like
  "To block UPI", and email senders without a name show the bank ("Axis Bank", not "alerts")
- Recent detections (Settings → Detection keywords) shows what happened to each bank SMS or email, and
  warns when SMS permission is off
- Accounts can have the last digits of their account or card; detected payments naming them go to that account (#6)
- *Delete all entries* also deletes Money owed (#6)
- *Reset app* erases everything and starts fresh, after typing RESET (#6)
- Automatic backup: choose daily, weekly or monthly, how many files to keep (1–5), and see when the last
  backup ran (#6)
- Confirmation dialogs use the frosted glass style (#6)
- Currency names no longer repeat ("Continue with AED", not "AED AED"), and letter symbols get a space ("AED 250") (#6)

## 1.3.0

- Home: choose one account on the balance card, like switching wallets; balance, spending, income and
  recent entries follow it, and Spent / Income open Activity filtered to it (#4)
- Detection keywords: add your own words for bank messages the built-in rules miss, and test any message
  to see what would be suggested (Settings, under SMS and email detection) (#4)
- Repeat every month: the calendar unlocks later days, so a salary or bill can start on its real date
- Deleting an entry logged by a subscription or recurring income can stop that subscription too, including
  repeats added without a note
- Plan counts recurring income too (e.g. "8 active · +₹75,000 coming in")
- New recurring income shows income templates (Salary, Freelance, Rent received, Interest…), not Netflix and Rent
- Subscriptions and recurring income can be paid from or into a chosen account (e.g. salary into the bank)
- Settings: *Report a problem or suggest an idea* opens GitHub issues
- Budget: the header button is gone; a small pencil on the budget card shows it opens the editor

## 1.2.2

- Home: *Spent this month* and *Income* open Activity on the matching tab, and an income card under
  *Upcoming* (like Salary) opens Subscriptions on Income
- Activity: the Income tab's card shows income; tapping an entry logged by a subscription or recurring income
  opens Subscriptions (swipe right still edits that one entry); swiping right now says *Edit*
- Budget: tapping the *Left* card opens the budget editor
- Plan: Accounts removed from *More* (it's on Home)
- Add screen: only today is labelled; other days show their weekday
- AI chat keeps answering if you leave the screen, the conversation is still there when you return, and a
  *Stop* button cancels an answer
- Subscription totals no longer show paise

## 1.2.1 (withdrawn)

Replaced by 1.2.2. Everything below is included in it.


- **Deleted entries** (Settings → Data): everything you delete is kept so you can restore it later. Filter by
  when it was deleted (today, 7 days, 30 days or any dates), restore or delete for good one by one or all at
  once, and choose how long to keep them (30 days, 90 days, 1 year or forever). Receipt photos come back too
- Email detection reads only alerts from banks, cards and payment apps. Shop receipts, LinkedIn, newsletters,
  bank offers and loan promotions are skipped without being opened
- Fixed: Undo didn't bring back an entry that was the only one on its day
- Smoother Activity list: deleted rows fade out while the rest glide into place, and Undo slides them back

## 1.2.0 (withdrawn)

Replaced by 1.2.1 because Undo could fail to bring back an entry. Everything below is included in 1.2.1.


- **Payments from email:** connect Gmail, Yahoo, iCloud, Zoho or any IMAP mailbox with an app password
  (Settings → Detect payments in email). Bank alerts and shop receipts show up on Home to confirm, like SMS.
  Read-only over TLS, only payment emails, nothing but the amount, merchant and date is kept, and the
  password is encrypted and deleted on disconnect
- SMS detection no longer suggests a payment twice when the bank sends two alerts, or when you've already
  logged it yourself
- Smoother swipes in Activity: a deleted row slides away and the list closes the gap smoothly, and swiping
  right opens the editor without the row jumping back underneath it. The edit and delete icons slide in
  and out with the row instead of popping
- Undo after deleting now looks like the rest of the app, sits above the tab bar (it was hidden behind it),
  and stays for 8 seconds even if you switch tabs, so a delete made while swiping between tabs can be undone
- Swiping an entry left shows a small red *Delete* once letting go would delete it
- Plan's last section is now called *More*, since it holds Money owed as well as setup
- Test builds (*Leftovers Dev*) have an amber icon so they're never mistaken for the real app

## 1.1.1

- Calmer add screen: the note sits on its own line, the account is one tap-to-change button, and repeat,
  split and receipt are small icons. A long note no longer pushes the receipt button off screen
- Removed voice entry
- Sheets (like *Money owed*) no longer show a stray outline where the keyboard was

## 1.1.0

**New**
- Swipe sideways to move between Home, Activity, Insights and Plan; tabs slide in the direction you go
- Voice entry: tap the mic on the add screen and say *"250 for lunch"*
- Filter Activity by account, category or #tag; tags in notes group entries across months with a total
- Subscriptions every 3 or 6 months, and *Skip the next one* for a single payment
- Spots repeating expenses that look like subscriptions and offers to add them
- Total balance shows where it's heading by the end of the month
- Money owed: track what you lent or borrowed (Plan → Money owed)
- Share the monthly recap as an image
- Optional backup password: backups are encrypted with AES-256

**Under the hood**
- Database upgrades are tested from version 2 to the current one
- Insights changes month with the arrows (a sideways swipe now switches tabs there too)

## 1.0.6

- Yearly subscriptions: pick the month and day; they're logged once a year and count as their monthly
  share in the Subscriptions and Plan totals. The AI assistant can add them too
- The AI assistant has its own chat icon, so it no longer looks like the monthly recap
- Fixed weekly automatic backup sometimes writing a duplicate file on the day it was turned on
- Subscription totals are rounded to whole amounts

## 1.0.5

**AI assistant**
- More providers: Mistral, Groq, DeepSeek, Grok (xAI), OpenRouter and any OpenAI-compatible HTTPS server
- *Load models* lists the models your key can use; *Answer style* switches between Quick and Thorough
- Much faster: answers in seconds instead of minutes (lighter thinking, fewer round trips, Gemini Flash-Lite by default)
- Photograph or pick a screenshot of a bill and it proposes entries by category, adding up to what you paid
- Finds entries by date, and asks which one when several match instead of guessing
- Redesigned chat: message bubbles, typing indicator, clear action cards with Confirm / Not now
- Fixes: replies after a confirmed change now appear; *Confirm all* replies once; private notes are reported as private

**App**
- Back gestures no longer stutter: a back swipe now plays the same smooth animation as the back button
- Unit tests check every AI provider's request and reply format

## 1.0.4

**AI assistant (optional)**
- Connect Claude, ChatGPT or Gemini with your own API key, and disconnect at any time (the key is deleted)
- Ask about your spending, budget, subscriptions and goals, or tell it what to add, edit or delete
- Every proposed change waits for **Apply**; *Apply all* when there are several; read-only mode available
- Privacy guardrails: only what a question needs is shared (and shown), notes off by default, card/account/phone
  numbers, UPI IDs and emails hidden, key encrypted with the Android Keystore, chats not saved

**Improvements**
- Accounts show how each balance adds up, and flag entries dated before the account was added
- Add and edit screens slide up smoothly instead of morphing from the + button
- Recurring income now says "Received on…", and the Subscriptions summary follows the selected tab
- HTTPS-only network security config

**Fixes**
- The "Changes saved" message no longer draws a square behind its rounded pill

## 1.0.3

- Move every entry from one account to another, with undo
- Tap a category in Insights to see its entries; touch the daily chart to read any day; swipe to change month
- Spending trends in Insights
- Tap a digit to place a cursor in the amount and fix just that digit; the amount shrinks smoothly
- Split one entry across several categories
- Activity search also matches amounts
- Weekly automatic backup to a folder you choose
- Reminder the morning before a subscription is charged
- *Left this month* home-screen widget
- Smoother first opening of screens (baseline profile)

## 1.0.2

- Extra income (gifts, freelance…) adds to that month's budget, switchable per income category
- At the end of a month, choose whether what's left carries into the next (ask, always or never)
- Total balance across accounts on Home
- Tap a day in the Insights calendar to see its entries
- Budget gauge is centred and large amounts fit inside it
- Smoother scrolling and lower battery use: the background no longer redraws every frame
- Removed quick add

## 1.0.1

- "Made by" link in Settings
- Uses the display's highest refresh rate (90/120 Hz where available)

## 1.0.0

- First release
