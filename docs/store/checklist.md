# Before Google Play

Everything here is done by the person who publishes the app. Google's rules were
read on 30 December 2026; check them again if months have passed.

## 1. Before creating the account

1. Make an email only for WaveFret.
2. Write it in `docs/privacy/index.html`, in both places that say `CONTACT_EMAIL`.
3. Turn on GitHub Pages: the repository's Settings, Pages, Deploy from a branch,
   `main`, `/docs`, Save. The email must be committed and on GitHub first. Then open <https://ryutakinzoku.github.io/WaveFret/privacy/>.

## 2. The account

1. Create a personal developer account in [Play Console](https://play.google.com/console).
   It costs US$25, once, and Google may ask for an ID and a card in your legal name.
2. **Decide "trader" or "non-trader" before answering.** Planning to earn from the
   app counts towards being a trader, and a false answer isn't allowed. A trader's
   phone number and address are shown on the app's page.
   [Google's explanation](https://support.google.com/googleplay/android-developer/answer/17594752?hl=en).

## 3. The file to upload

1. In Android Studio: Build, Generate Signed App Bundle or APK, Android App Bundle.
2. Choose Create new. Keep the key file outside this folder.
3. Save the key file and its password in a password manager, and a copy of both
   away from the laptop. Never put either in the repository.
4. Choose `release`. Upload the `.aab` file it makes to a closed test.

## 4. Google's forms

| Form | Answer |
|---|---|
| App name, descriptions, category | `store-page.md` |
| Graphics | `icon.png`, `banner.png`, and screenshots taken on a phone, without famous song names |
| Privacy policy | the address in step 1 |
| Ads | no |
| Sign-in needed | no |
| Age | 13 and over |
| Content rating | fill in the questionnaire; the app has no violence, chat or purchases |
| Advertising ID, if asked | not used |
| Countries | all |
| Data safety | Yes, data is collected, only by Google's ML Kit: diagnostics and an installation identifier, for analytics, sent encrypted. Compare with [ML Kit's list](https://developers.google.com/ml-kit/android-data-disclosure) on the day. Sound, photos and songs aren't collected: they stay on the phone |

## 5. Testers

Google asks for at least 12 people who stay in the test for 14 days in a row.
Invite 15 to 20. They need an Android phone and a Google account, and each one
opens the test's link and joins. Google asks for people like the app's future
users, and may ask for more testing if they hardly use it. It doesn't ask for bassists.

1. **One experienced player**, such as a teacher. Ask for 20 minutes with the app,
   then ask whether they know students who would try it.
2. **Players from the internet**: bass groups on Reddit, Discord, Facebook and
   TalkBass, in English and Spanish. Read each group's rules before posting.
3. **Friends and family without a bass.** They can try "Name the note" in ear
   training, the song library, writing a song and both languages. That tests
   the app, not whether it teaches bass.
4. Don't use groups that swap or sell tests: those people don't keep playing, so
   they can't tell you if the app works.

A post to adapt:

> I'm learning bass and made a free Android app that listens to you play and
> tells you which notes were right. I need people to try it for two weeks and
> tell me what doesn't work. No ads and no account in the app. You need a
> 4-string bass and an Android phone. Want to try it?

> Estoy aprendiendo bajo e hice una aplicación gratis para Android que te escucha
> tocar y te dice qué notas tocaste bien. Busco personas que la prueben dos
> semanas y me digan qué no funciona. No tiene anuncios ni pide cuenta. Necesitas
> un bajo de 4 cuerdas y un teléfono Android. ¿Quieres probarla?

Before the 14 days, watch one beginner and the experienced player use it alone.
Say nothing, and write down where they stop.

From the first day, keep notes: how hard it was to find people, what they used,
what they said and what you changed because of it. Google asks for all of it.

## 6. After the 14 days

1. **Publish when** at least 5 testers still play in the second week without a
   reminder, and nobody has a crash that stops them.
2. In Play Console, apply for production access and answer from your notes.
3. Google usually replies within 7 days.

## 7. Moving your own progress

Recordings are never in the saved file. Share the ones worth keeping before
deleting any copy of the app.

**Now, from the old app to this one.** Both can be on the phone together.

1. Install 0.49.0 over the old app, without deleting it. If the phone refuses,
   stop: deleting the old app would lose your progress.
2. Settings, Save my progress.
3. Install this version from Android Studio. It appears as a second WaveFret.
4. In the new one: Settings, Restore. Check your songs, streak and minerals.
5. Only then delete the old one.

**Later, from Android Studio's copy to Google Play's.** These can't be together:
save, check that the file is there, delete, install from Google Play, restore.

## Later

The app can stay free and sell something inside it, but an app published as free
can never become a paid one. Write down each month how many people installed it
and how many still play: those are the real numbers to show.
