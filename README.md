# Clean TV

An ad-free home screen for Android-based Fire TVs: a clock, every installed app in a scrolling grid, and six backgrounds.

**Install:** open `https://github.com/cweidman2/clean-tv/raw/main/v6.apk` in the Downloader app on the TV.

**Build:** needs the Android SDK and a signing key at `cleantv.jks` (not in this repository), then run `gradle assembleRelease`.

**Home button:** opens Clean TV. Press it again there for Amazon's home screen, or turn this off in Settings. Fire OS 8 needs one command first, from a computer on the same network: `adb shell pm grant home.cleantv android.permission.WRITE_SECURE_SETTINGS`. Then open Clean TV once.

**Score ticker:** press OK on Scores and type the address of a league site that serves a `live.json` with lineups and scoring rules. Player stats come from Sleeper.

Logos come from [Simple Icons](https://simpleicons.org) and are trademarks of their owners. This is a personal project, not affiliated with them.
