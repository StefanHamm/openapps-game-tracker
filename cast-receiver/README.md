# ScoreDeck Google Cast Custom Web Receiver

Static Custom Web Receiver for Google Cast (Chromecast / Google TV / Android TV) that renders live ScoreDeck scoreboards over the custom message channel `urn:x-cast:com.scoredeck.scoreboard` without photo-reload flicker or LAN HTTP mixed-content issues.

## Local Preview

Open `index.html?demo=1` in any desktop browser to preview the TV layout.

## Deploy & Enable Custom Web Receiver Mode

1. **Host `cast-receiver/` over HTTPS** (required by Google Cast), for example via GitHub Pages (e.g. `https://<user>.github.io/<repo>/cast-receiver/`).
2. **Register the receiver** in the [Google Cast SDK Developer Console](https://cast.google.com/publish/) as a **Custom Receiver** pointing to your hosted `index.html`, and copy the generated **Application ID** (8 hex characters, e.g. `3AAB2A72`).
3. **Configure the App ID** in your Android build by adding to `local.properties` (or `gradle.properties`):
   ```properties
   scoredeck.castReceiverAppId=YOUR_APP_ID
   ```
   Or pass `-Pscoredeck.castReceiverAppId=YOUR_APP_ID` to Gradle.

When `scoredeck.castReceiverAppId` is set, ScoreDeck automatically switches Google Cast sessions from Default Media Receiver JPEG mirroring (`CastScoreboardMirror`) to the bidirectional JSON snapshot channel (`CastMessageChannel`) on `urn:x-cast:com.scoredeck.scoreboard`. When unset, ScoreDeck falls back cleanly to Google's Default Media Receiver (`CC1AD845`).
