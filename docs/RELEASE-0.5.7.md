# 0.5.7

One change, asked for after 0.5.6 shipped.

**The update line could appear on the newest build.** The app read its own version with
`getPackageManager().getPackageInfo(...)` and, if that threw, fell back to `"0"`. Compared against
a release tag, `"0"` is older than everything, so the app would tell the reader a newer release
existed while he was already on it.

Now an unreadable version is treated as unknown: the app says nothing at all rather than guessing,
and `UpdateCheck.newerTag` returns null when the installed version is null.

Nothing else changed. Same screens, same content, same behaviour as 0.5.6.
