# 0.5.5

Two defects he reported from the phone he installed 0.5.4 on, both reproduced in a test before
being touched, and the cause of each written down here.

## 1. The recitation stopped when he turned the page

**What he saw:** «بشغّل التلاوة، بتشتغل شوية، وأول ما أروح للآية اللي بعدها بتقف.»

**Cause:** the page-change path called `stopAudio()` in three places: opening the printed plate,
turning the page inside it, and building the text page. So the first page turn after pressing play
ended the recitation, every time, on both the plate and the text page.

**Fix:** the page is where he is reading, not a reason to stop what he pressed play on. The three
calls are gone. The recitation still stops when he leaves the reading surface (the index, another
tab), changes the reciter, presses stop, or leaves the app — that last one in `onStop`, unchanged.

**Test:** `RecitationTest.turningThePageDoesNotStopTheRecitation` starts a recitation, turns the
plate, turns the text page, and asserts the player is still on the same ayah. It failed before the
fix on the first assertion.

## 2. Page flipping still had problems

**What he saw:** «الصفحات لسه فيها مشاكل.» Not the 0.5.3 hang, which was fixed and is pinned by
`SwipeStressTest`: this is a different defect.

**Cause:** `PageView` decides once per gesture whether the drag turns the page or pans it. A gesture
that panned — a vertical drag, or any drag while the page was zoomed in — left the view in
`MODE_PAN`, and the mode was only reset when the gesture had been a page turn. So after one
vertical drag, every sideways swipe panned instead of turning: the page stopped flipping until he
left the page and came back to it.

**Fix:** a new gesture always starts clean (`clearPaging()` on every `ACTION_DOWN`, and the mode is
cleared on release), whichever mode the last gesture ended in.

**Tests:** `FlipProbeTest.aVerticalDragDoesNotStopThePageTurning` and
`FlipProbeTest.aTurnStillWorksAfterZooming` both failed before the fix and pass after it. The same
file also pins the text page across eight alternating swipes and both ends of the book.

## What did not change

Nothing visible. Same screens, same cards, same content as 0.5.4.
