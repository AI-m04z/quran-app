# 0.5.6

A sweep over the 0.5.5 build, not a new feature. Two fixes were re-tested the way they failed
before, and one more defect in the same area was found and fixed.

## Re-checked, still holding

- **The recitation survives a page turn.** `RecitationTest.turningThePageDoesNotStopTheRecitation`
  passes on this build and fails on the 0.5.4 code (`1db4316`), which is how it was reproduced the
  first time.
- **The flip gesture does not latch.** `FlipProbeTest.aVerticalDragDoesNotStopThePageTurning` and
  `aTurnStillWorksAfterZooming` both pass here and both fail on `1db4316`.

## Found in the sweep

**The recitation kept playing after he left the reading screen, with the controls gone.** The player
bar is part of the content the tab owns, so switching to الأذكار, الصلاة or المناسبات cleared it
while the audio ran on: sound with no visible pause and no visible stop, and the only ways out were
to come back to the reading screen or leave the app.

Fix: leaving the reading tab ends the recitation, the same way opening the index does. Turning a
page still does not. `FixSweepTest.leavingTheReadingTabStopsTheRecitation`.

## Also now covered by tests

`FixSweepTest` pins what the release notes claim, so a later change cannot quietly break it:

- the bar still names the ayah and still offers pause after a page turn, and pause and resume work
- stepping to the next ayah still plays after the page has been turned
- two swipes with no pause between them both land, on the plate and on the text page
- a double tap zooms in, a sideways drag then pans instead of turning, the second double tap
  returns to 1x, and the page turns again

## Not verifiable here

Everything above runs on Robolectric against the real activity, layouts and gesture code, not on a
phone. What a device adds that this cannot: how the turn feels under a real finger at 60 or 120 Hz,
whether the audio decoder starts fast enough on his phone that the first ayah is not clipped, and
whether his OEM's battery manager kills the player. None of those are claimed fixed.
