# Kseri 0.4.0 — Forge 1.20.1
Java 17. Place a card mat made from paper and green carpet on your own furniture. Right-click for a normal Minecraft-style screen. No camera switching or world-space cards. The mat has a decorative deck.

## Gameplay
1v1 or computer. Enter a target (default 101). Both players see the four opening cards; after the first move only the top pile card is shown. Every played card slides toward the pile before the server resolves capture. Escape pauses the entire match, including bot and reveal timers; right-click the same mat to resume. End game terminates the match for both players after confirmation. Disconnecting, dying or breaking the mat ends the session. Sessions are not persisted across restarts.

## Scoring
2 clubs and 10 diamonds = 2; aces and jacks = 1; xeri = 10; jack on jack xeri = 20; most captured cards = +4 (no bonus on tie). Four cards per player per deal. Total and current round shown separately. Match finishes after the full deck when the leading total meets the target.

## Assets
Original 64x96 pixel-art card textures (52 faces and a burgundy/gold back) and Minecraft default UI font; no MineVegas assets included. Previous table block ID retained, old table blocks become mats. Build with JDK 17 and Gradle 8.1.1 via gradle build. Both server and client require the same mod version.

When a match is paused, the card mat changes to a scattered-card decorative model for all clients; resuming or ending restores the stacked deck. Decorative faces do not expose actual player cards. A saved paused model resets if its in-memory match no longer exists.

Card ranks use bitmap corner lettering, black suits, mirrored court portraits and ivory paper. No grass-block decoration. All cards are packed in a 512x672 texture atlas.
