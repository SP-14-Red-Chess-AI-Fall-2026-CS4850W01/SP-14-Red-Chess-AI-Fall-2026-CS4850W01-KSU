# SP-14 Red — Chess Game with AI

Java 17 desktop prototype for CS4850, using JavaFX and ChessLib 1.3.7.

  <table>
  <tr>
    <td align="center">
      <a href="https://github.com/Flecherth">
        <img src="https://github.com/user-attachments/assets/bbc2f551-662a-404d-a2e2-8948777f3624" width="120px;" alt="Nicholas Lionetti"/><br />
        <sub><b>Nicholas Lionetti</b></sub>
      </a><br />
      <sub>Developer</sub>
    </td>
    <td align="center">
      <a href="https://github.com/CertifiedLikenessUtility">
        <img src="https://github.com/user-attachments/assets/2357270d-116d-4b51-9eaf-84c8a8f7b4ab" width="120px;" alt="Nathanael Tappin"/><br />
        <sub><b>Nathanael Tappin</b></sub>
      </a><br />
      <sub>Developer</sub>
    </td>
    <td align="center">
      <a href="https://github.com/Lord-Butter">
        <img src="https://github.com/user-attachments/assets/6fbe4f1e-a6ba-422d-9840-cf9655445229" width="120px;" alt="Nicholas Spaulding"/><br />
        <sub><b>Nicholas Spaulding</b></sub>
      </a><br />
      <sub>Developer</sub>
    </td>
    <td align="center">
      <a href="https://github.com/jcortes28-hash">
        <img src="https://github.com/user-attachments/assets/25244507-20bf-41bb-b6ad-0e5574bf698c" width="120px;" alt="Jose Cortes"/><br />
        <sub><b>Jose Cortes</b></sub>
      </a><br />
      <sub>Tester and Documentation</sub>
    </td>
  </tr>
</table>

## Links to our Documentation
Repository Link: https://github.com/SP-14-Red-Chess-AI-Fall-2026-CS4850W01/SP-14-Red-Chess-AI-Fall-2026-CS4850W01-KSU/

Presentation Link: https://youtu.be/K81K7ITdLPM

Report Link: https://sp-14-red-chess-ai-fall-2026-cs4850w01.github.io/SP-14-Red-Chess-AI-Fall-2026-CS4850W01-KSU/Final%20Report.docx.pdf

## Run locally

Install **JDK 17** and **Apache Maven 3.9+**. Clone this repository, open its folder in IntelliJ IDEA, and import `pom.xml` as a Maven project. Set the project SDK to Java 17.

```sh
mvn clean test
mvn javafx:run
```

Use a desktop session to run JavaFX. Maven downloads the platform-specific JavaFX libraries; no separate JavaFX SDK is needed. ChessLib is downloaded from JitPack, which must be reachable.

## Play

Select a mode, human side, and AI search depth, then click **New Game**. Click a piece to highlight its legal destinations, then click a destination. Promotion offers all four pieces. Coordinate labels are printed on each square. Settings apply when a new game starts. AI self-play supports Pause/Resume. New Game cancels previous AI work and confirms before discarding an active game.

For online PVP run ServerMain.java and have two instances of the main application running (mvn javafx:run in the terminal). Player 1 creates the online game and gives the IP and game ID to Player 2 to join by inputting these values in the menu.  

The prototype supports legal moves, castling, en passant, promotion, checkmate, stalemate, and ChessLib draw detection. It automatically ends the game when ChessLib reports a draw; tournament claim-based draw handling is not implemented. Move history uses coordinate notation, not SAN. The AI uses negamax/minimax with alpha-beta pruning and material evaluation at depths 1–3. It is intentionally a basic student engine.



## Code ownership and next tasks

| Component | File | Owner | Next task |
|---|---|---|---|
| Networking | `ChessServer.java` `GameManager.java` `GameMessage.java` `MultiplayerEngine.java` `ServerMain.java` | Nicholas Lionetti | Expand online integration to beyond same Wi-Fi |
| AI search, Chess Engine, and evaluation | `MinimaxEngine.java` `ChessApp.java` `GameSession.java` | Nathanael Tappin | Create a move timer |
| JavaFX interface, Aggressive and Defensive AI | `ChessEngine.java` `AggressiveEngine.java` `DefensiveEngine.java`| Nicholas Spaulding | Introduce black side orientation |
| Testing and release | `ChessTest.java`, build workflow | Jose Cortes | Test defensive and aggressive engines and online PVP |

These assignments follow the planning roles and can be changed by the team.

Only `GameSession.play` commits live moves. Search receives an independent board clone and runs on a background executor. A generation token prevents old results from entering restarted or paused sessions. No network service or account is required at runtime.

## Validation

`mvn verify` runs tests for illegal-move integrity, snapshot isolation, checkmate, special moves, and AI legality/mate selection. GitHub Actions runs the same build. Before calling this a release, manually verify all modes, promotion choice, pause during search, restart during search, and close during search on Windows and macOS. GUI automation is not yet included.

## Dependencies

- [ChessLib](https://github.com/bhlangonijr/chesslib), Apache-2.0
- [OpenJFX](https://openjfx.io/), GPLv2 with Classpath Exception
- [JUnit](https://junit.org/), EPL-2.0

The team's own source license has not yet been chosen. This is a development prototype, not the final semester submission.

## Team code walkthrough

Read [TEAM-CODE-GUIDE.md](TEAM-CODE-GUIDE.md) for the reading order, event flow, threading rules, and a map of where to make changes. Java source and tests include explanatory comments.
