# HearID profile page

Status: approved on 2026-12-30 (the "Pair" look), for version 1.0.2. Soundcore Liberty 5 only.

## Why

Owners want to see what the HearID test in the Soundcore app saved in their earbuds, and to change it, without that app.

## Approaches

One big curve for both ears, two mirrored wings, or one curve and color for each ear. The last one, "Pair", was picked: a difference
between the ears is visible, and each ear can be dragged on its own.

## The page

- Opened from the HearID row on the Equalizer page and from search. The row keeps its switch.
- Title with Undo, the on/off switch, then **Original | Yours**, then a blue card for the left ear and a warm one for the right.
- Original is what the test saved. Budzy never changes it and it cannot be dragged.
- Yours starts as Original. Bands move in half dB steps up to 6 dB each way. Values nobody touched keep their tenths.
- "Move both ears together" moves the other ear by the same amount. "Start over" makes Yours equal to Original again. Both can be undone.
- "Copy profile" shows the numbers first, then copies them. They hold nothing about the owner.
- With HearID off or the earbuds away, the page can be read but not changed.
- Without a profile, it says where to make one.

## In the earbuds

The profile has two places for curves. Bytes 1 to 20 hold the test's result (Original), bytes 26 to 45 a custom curve (Yours), and
byte 25 says which one sounds: 0 for Original, 1 for Yours. Byte 25 set to 2 means a music style, which only the Soundcore app
understands: Budzy shows Original for it and changes nothing except switching HearID off.

- Changes show at once, and the latest one wins. After sending, the earbuds are asked for their state and that answer counts.
- If they did not keep a change, the page goes back and says so.
- A copy of the profile is saved on the phone before every change.

## Not known yet

Writing a profile has not been tried on real earbuds. How the Soundcore app turns test answers into a curve is not known either.
