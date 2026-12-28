# Release checklist

**Hold distribution under this identity pending clearance.** The following is a public-source screening performed on 28 December 2026. It cannot establish trademark rights, approval by a store, or absence of similar marks.

## Name and tagline

- [SUNA – Make Your Own Song](https://apps.apple.com/gb/app/suna-make-your-own-song/id6825392087) is an existing use in music software. [Suna on Google Play](https://play.google.com/store/apps/details?id=com.unaryx.suna) is another use in a different category.
- [Alibaba's Chinese trademark listing 58896199A](https://tm.aliyun.com/detail/a517_58896199A_9) reports SUNA for class 9 goods including downloadable mobile application software. Confirm current status and scope with the official register before considering that market.
- [US serial 86367123](https://trademarks.justia.com/863/67/just-86367123.html) reports JUST LISTEN for audio goods. Check the [current USPTO record](https://tsdr.uspto.gov/#caseNumber=86367123&caseSearchType=US_APPLICATION&caseType=DEFAULT&searchType=statusSearch). A related word or category alone does not settle [likelihood of confusion](https://www.uspto.gov/trademarks/search/likelihood-confusion).
- Searches included Suna, Suna Player, सुन, com.suna.player and Just listen. Indexed search did not establish availability in Nepal or of the application ID. Repeat in [Nepal's Department of Industry](https://www.doind.gov.np/), [WIPO](https://www.wipo.int/en/web/global-brand-database) and each intended territory. Include phonetic variants, transliterations, the logo and related software, sound and entertainment goods. Obtain qualified local advice or rebrand before release.

## Gates

- [ ] Confirm name, tagline, artwork and package availability for each target market.
- [ ] Review [Google Play permissions](https://support.google.com/googleplay/android-developer/answer/14115180) and [target API](https://developer.android.com/google/play/requirements/target-sdk) at submission. Justify ongoing video access as a core library function and declare the playback foreground service.
- [ ] Check data safety answers against the merged release manifest and all dependencies.
- [ ] Test signed builds on real hardware, including audio focus changes, Bluetooth and removable storage.
- [ ] Use a maintainer-controlled signing key and verify install, update and restoration. Keep secrets outside the repository.
