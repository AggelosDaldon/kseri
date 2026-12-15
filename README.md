# Xeri 0.6.2 — Forge 1.20.1
Java 17. Place a card mat made from paper and green carpet on your own furniture. Right-click for a normal Minecraft-style screen. No camera switching or world-space cards. The mat has a decorative deck.

## Gameplay
1v1 or computer. Enter a target (default 101). Both players see the four opening cards; after the first move only the top pile card is shown. Played cards appear instantly on the pile; the existing server reveal delay stays so the last card can be seen before capture. The pile has visible underlying card edges only when more than one card is present. The deck counter is on the left, printed on the back of the deck. Escape pauses the entire match, including bot and reveal timers; right-click the same mat to resume. End game terminates the match for both players after confirmation. Disconnecting, dying or breaking the mat ends the session. Sessions are not persisted across restarts.

## Scoring
2 clubs and 10 diamonds = 2; aces and jacks = 1; xeri = 10; jack on jack xeri = 20; most captured cards = +4 (no bonus on tie). Four cards per player per deal. Total and current round shown separately. Match finishes after the full deck when the leading total meets the target.

## Assets
Original 64x96 pixel-art card textures (52 faces and a burgundy/gold back) and Minecraft default UI font; no MineVegas assets included. Previous table block ID retained, old table blocks become mats. Build with JDK 17 and Gradle 8.1.1 via gradle build. Both server and client require the same mod version.

When a match is paused, the card mat changes to a scattered-card decorative model for all clients; resuming or ending restores the stacked deck. Decorative faces do not expose actual player cards. A saved paused model resets if its in-memory match no longer exists.

Card ranks use bitmap corner lettering, traditional black clubs/spades and red diamonds/hearts, mirrored court portraits and ivory paper. No grass-block decoration. All cards are packed in a 512x1024 texture atlas.

Version 0.5.0: Redesigned court art with mirrored pixel portraits and compact single-pip number cards; reserved rank corners. Original custom felt, rim and card textures with explicit UVs; paused mat uses four individually spaced cards, without overlapping surfaces. No slide animation.

0.6.0: Random first starter, alternating rounds, sequential deals, captured-card stacks, visible Xeri cards, capture flight, cleaner GUI and thin flat felt. Audio cues use registered custom sound events. The distributable jar must contain the five original OGG files under assets/kseri/sounds; there is no vanilla fallback.

0.6.1: Xeri display name, centered right-side turn indicator, compact pile count and no redundant Xeri label. Computer waits 100 server ticks after each round's opening deal before its first move. Internal mod ID remains kseri for world compatibility.

0.6.2: Card placement volume increased by 25% and capture/rustling by 35%, with the other original cues unchanged. Craft a Xeri Guide with a book and paper, or find it in Functional Blocks in creative. Eleven read-only pages explain setup, the deal, captures, Xeri, scoring and round flow, localized in English and Greek.
