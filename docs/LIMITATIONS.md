# Limitations (Android app 1.7.0)

| Item | Status |
| --- | --- |
| Web GraphQL path | Unofficial. Query IDs rotate, so update `android/.../data/GraphQL.kt` when calls start failing. X may rate-limit or lock accounts |
| Follow / unfollow on web-only accounts | Not wired yet. Works when the account also has OAuth |
| Lists on web-only accounts | Need OAuth (ListsManagementPageTimeline is not wired yet) |
| Alerts on the web path | Mentions search (`@you -from:you`), not the full notifications timeline |
| Trends | Live from the Explore "Trending" timeline on the web path. Labelled suggestions otherwise |
| Media upload in the composer | Not implemented. Text, replies and quotes only |
| HLS-only videos | Not saved. Only direct MP4 variants are offered |
| Direct messages, Communities, Spaces | Not implemented |
| Automated Android unit / UI tests | None yet. CI builds debug and release APKs only |
| Real-device testing | Not run by the build agent |
