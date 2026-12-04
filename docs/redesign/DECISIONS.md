# Zana phone app: the six decisions

Decided 4 Dec 2026. The owner decided question 3. The other five were handed to the architect and follow the scope plan's recommendation; the owner can change any of them. "Cost to change" says how late that is still cheap.

**The rule behind all of them (owner, 4 Dec): simple and fast.** Fewer steps and fewer screens wherever possible. A cashier goes from opening the app to selling in one tap, and nothing technical is ever shown.

| # | Question | Decision |
|---|---|---|
| 1 | What is the app for first? | The till, plus approvals |
| 2 | Save records the same way as Studio? | Yes; till sales keep the safe offline queue |
| 3 | Sign in with the Zana account only? | Yes (owner). No server, no Site ID, no shop to pick |
| 4 | Drop the per-shop colour presets? | Yes, one Zana look |
| 5 | Screens with no phone drawing? | Ask the designer for Insights; sign-in now has a drawing |
| 6 | Where are theme and language saved for now? | On the phone, until the account can store them |

## 1. The till first, plus approvals

A cashier who keeps selling when the network drops is the one thing the phone app does that Studio in a phone browser cannot. Owners and managers already use Studio on their phones for everything else, so nothing is taken away from them.
**Unblocks:** the till, sign-in and offline work can be planned now. Lists, Insights and Ask Zana wait until after the pilot.
**Cost to change:** low. The look, the building blocks and the app frame are the same either way.

## 2. The phone saves records the same way Studio does

A customer or a product then behaves the same on the phone and on the computer, so staff learn it once and the numbers always agree. Sales still go through the queue that never loses a sale and never sends one twice.
**Unblocks:** the till is built on what Studio already uses, without waiting for new engine work.
**Cost to change:** medium once the till is built, so it is settled before the till work starts.

## 3. Sign in with the Zana account only (owner's decision)

Staff type their email and password, or a code we email them, and the app opens in their shop. Zana already knows which shop they belong to, so nobody picks or types a shop, a server address or a "Site ID".
- Someone with several shops opens the one they used last. A "switch shop" choice is shown only where the design draws it, and only for people with more than one shop.
- The old set-up screens are removed: server address, Site ID, "check server" and the company picker. The technical fields stay in our own test builds only.
- To save steps, the app does not ask "is this your own phone?" and does not show an "Open your shop" page. People stay signed in until they tap Sign out.
**Unblocks:** sign-in. Email and password works with Cloud as it is today. The emailed code, and opening the shop used last, each need one small Cloud change.
**Cost to change:** low.

## 4. One Zana look, no per-shop colours

Every shop gets the same clear, tested screens: black buttons, white pages, one blue for "you are here". Colours mean the same thing in every shop (red is always a problem, amber is always waiting), which is safer at a till. A shop shows who it is by its name, and by its logo later.
**Unblocks:** the look-and-brand work deletes the old colour code instead of carrying it.
**Cost to change:** low.

## 5. Ask the designer for the Insights phone drawing

The "Sign in to Zana" page and the new native-app page were saved on 4 Dec, so sign-in is built from a real drawing. Insights still has only a squeezed computer page. A drawn screen is built once; a guessed one is usually built twice. Insights comes after the pilot, so asking now delays nothing.
**Unblocks:** nothing waits. **Owner action:** please ask the designer for the Insights phone drawing.

## 6. Theme and language are saved on the phone for now

Dark or light is remembered on that phone straight away. When the account can store the choice (Studio is waiting for the same thing), it will follow the person to every device, with no change to how it looks.
**Unblocks:** the profile page in the app frame.
**Cost to change:** low. Only where the choice is kept changes.

## 7. The first page after signing in (owner, 4 Dec)

**Decision: anyone who has a till opens straight on the till. Everyone else opens on a home page called "Today". Today is also a tab for everyone.**
A cashier is selling one tap after opening the app. People without a till see at once what is waiting for them: a welcome line, what needs their attention, quick actions, and their apps. These are the same sections as the home page in Studio, so it feels familiar.
The designer has not drawn Today for the phone yet (the "home redesign at 390" drawing is the Zana website's home page). The owner allowed us to build it now from the parts and phone rules already in the design book, with nothing new invented. "Resume work" is left out for now because the phone has nothing to resume until records arrive.
**Owner action:** ask the designer to draw the phone Today page. When the drawing exists, we change the page to match it.
**Cost to change:** low. It is one page built from shared parts.

## Already ruled, unchanged

The pilot is cash only: no M-Pesa, no credit sales, no printing or receipts, no eTIMS, no "sell as a custom item". Hold (park a sale) stays in.

## Owner answers 2026-12-04

- Cashiers use their own phones, so there is no "Is this your own phone?" step at sign-in.
- Fingerprint or face unlock after 5 minutes of not using the app: yes, for the pilot, as the native design says. It is built as its own ticket (G1) after the landing work (D3).
- The production Cloud address is https://cloud.kora.mradiafrica.com.

## Till product picker: all products first (owner, 4 Dec)

- The till shows every product by default. One row of filter chips sits above the grid: All (chosen at the start), Favourites, Recent, then one chip per category from the catalogue. Favourites is hidden when the shop has none, Recent when nothing was sold yet.
- Search works across all products and combines with the chosen chip. The chosen chip is kept across rotation and the app being closed by the phone.
- The "Favourites are the owner's N fastest sellers" note is gone, because the start view is no longer Favourites.
- This overrides the design board's Favourites / Recent / Categories tabs. The board should be redrawn to match.
