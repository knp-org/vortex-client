# Casting videos to a TV

Open a video and tap **Cast to TV** in the upper-right corner. Choose a Chromecast
or Google Cast-enabled TV on the same network. The phone's play/pause and seek
controls now control the TV. Use **Subtitles** to select one of the video's
available subtitle tracks. Tap the Cast icon again for receiver volume and
disconnect controls.

Playback transfers at the current position and preserves paused/playing state.
Disconnecting returns to that position on the phone. If the app is in the
background or the connection is suspended, phone playback stays paused. Casting
continues when the phone is locked or the app is backgrounded; leaving the video
screen with Back pauses playback. Reopening the same video rejoins its session.
Watch progress and next-episode playback use the TV's position while the player
screen is open, including when it is backgrounded.

The TV fetches video and WebVTT subtitles directly from Vortex using the existing
authenticated stream URLs. For a server running on the phone, Cast automatically
replaces `localhost`/loopback addresses with the phone's current Wi-Fi address in
video, subtitle, and local artwork URLs. The server must listen on its Wi-Fi
interface (for example, `0.0.0.0`), and the TV must be on the same network. Local
playback keeps its original URL. For other servers, configure a LAN IP or hostname
the TV can reach. Emulator-only addresses and private VPN routes available only
to the phone will not work. HTTPS certificates must be trusted by the receiver.

This uses Google's Default Media Receiver and requires Google Play services on
the phone. Local playback remains available without them. Chromecast-compatible
MP4 (typically H.264/AAC) is the baseline format. There is no automatic Cast
transcoding; container, codec, resolution, and audio support depend on the
receiver. A receiver playback failure shows an error and returns to local
playback. This does not add Miracast, DLNA, or whole-device screen mirroring.

## Verification

Run `:app:assembleDebug :app:testDebugUnitTest` with Gradle 8.9, JDK 17, and
Android SDK 35. Handoff tests cover pause state, reconnects, cleared receiver
timelines, background disconnects, different servers, and missing Cast services.
Converter tests cover authenticated video/subtitle URLs and resumed sessions.

On a physical phone and receiver, verify:

1. Start a compatible video, seek, connect, and verify the phone goes silent and
   the TV starts at the same position. Repeat while paused.
2. Seek and pause from the phone, change subtitles, and adjust TV volume from
   the Cast dialog.
3. Lock/unlock the phone; casting should continue without entering phone PiP.
4. Disconnect while foregrounded, then repeat while backgrounded or with Wi-Fi
   interrupted; there should never be two simultaneous audio streams.
5. Reopen the same video, then a different episode. Verify session reuse,
   next-episode playback, and saved progress.
6. Try an unreachable server or unsupported codec, then verify local recovery.
7. Verify local playback and PiP on a phone without Google Play services.
