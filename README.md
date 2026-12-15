# Kseri 0.2.0 — Forge 1.20.1
Java 17. First prototype for a physical 1×1 card table with a focused angled seat-focus camera and a transparent interactive screen (the cards are client-side overlays, not world-space models yet).

Craft using 3 green wool, 3 spruce planks and 2 sticks. Place with space for a 2×2 table. Right-click, enter any target from 1 to 10000 (default 101). Start against computer, or have a second player right-click the table before starting a 1v1 match. Click a card when it is your turn. The opening four cards are shown face-up separately. Each played card is shown for 24 server ticks before capture or turn resolution. Existing 2×2 tables become four standalone tables; remove extras manually. Escape/Leave ends the session. Both client and server need the mod.

## Rules
52 cards; 4 on the table initially, 4 per player each deal. Match the top rank or play a jack to take the pile. Matching a lone card is 10 points (jack on jack: 20). 2 clubs and 10 diamonds are 2 each; aces and jacks 1 each. Other cards are not scored. At the end of each round the player with more captured cards receives +4; a tie gives neither player the bonus. The last capturer receives leftovers. If nobody captured, the last player gets them. Match finishes after a full deck when the leading score reaches the target; tied scores require another round. Total includes current round. Both scores visible, opponent hand private.

## Build
Install JDK 17 and Gradle 8.1.1, then run `gradle build`. The rulesTest task simulates 100 matches. The Actions workflow is configured to compile and upload a jar if successful.

## Limits
Prototype: sessions are in memory; leaving ends match. 1v1 and computer only. No wagers, 2v2, spectators, persistent statistics, world-space cards, or custom sound assets yet. Table uses spruce and green wool. Card suit icons are flat black pixel art. In-game camera and multiplayer behavior must be verified with Forge clients.
