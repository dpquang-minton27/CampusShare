# CampusShare CS-01–CS-16 verification checklist

Target source: `merge-baocaocuoiky` commit `a3e3d6b44cd3747c52907d39eb5903e56659f82a`.

1. CS-01: tap Create Post repeatedly: only one transaction, one post, +10 points.
2. CS-02: register same student ID with two Auth users: second profile transaction fails.
3. CS-03: delete a post, disconnect while pending requests are reconciled, reconnect: all pending requests become rejected.
4. CS-04: verify Storage read/write permissions on PUBLIC/OWNER/HIDDEN/DELETED images. Token download URLs remain bearer URLs; inspect separately.
5. CS-05: bypass application services; direct write to award points, mutate admin-post fields, create post without reward: all denied.
6. CS-06: consent box is unchecked by default; no request without consent. Historical requests have no automatic requester contact publication.
7. CS-07: one of three uploads fails or post commit fails; new images are cleaned best-effort; old attached images remain.
8. CS-08: deny favorites write with Rules Emulator: UI does not display a success state.
9. CS-09: accept request before contactShares update: dialog never invents a phone number.
10. CS-10: cold start on a slow network: detail UI waits for initial post snapshots before reporting NotFound.
11. CS-11: pending/hidden/deleted and arbitrary reject reasons display distinctly.
12. CS-12: rotate both Create/Edit Post with unsaved local images and category/type values.
13. CS-13: fail verification email after Auth/profile creation: registration reports partial success, allows resend on login.
14. CS-14: local admin cannot restore or hard-delete DELETED/TAKEN/EXCHANGED history.
15. CS-15: Firebase default build requires JSON; Local Debug builds only with explicit Gradle property.
16. CS-16: run optional cleanup script to untrack backups without deleting local copies.

Run from Windows PowerShell (test project, NEVER production):

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest -PcampusshareBackend=local
firebase emulators:exec --project demo-campusshare-p0-test --only firestore "npm --prefix rules-tests test"
```

Firebase Rules must be deployed separately to the target Firebase project. Existing users created before student-ID reservations must be migrated, without overwriting other people's identifiers. Firestore access tests do not replace Android instrumentation or Storage Emulator tests.
