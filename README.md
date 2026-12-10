# Rage Code

Rage Code is a real-time multiplayer typing game for 2–4 players. Race to reproduce a code snippet while sending opponents timed sabotage messages. Reply correctly before the countdown ends to protect your progress.

## Proposal

### General idea

The game is a real-time multiplayer typing race. Players transcribe code excerpts while disrupting their opponents through timed messages. When a player receives a message, they have to choose a reply before the timer expires or risk losing progress.

The core loop combines fast, syntax-heavy typing with urgent replies. A live progress board shows how far each player has typed and who is leading. Players can target an opponent with a predefined message to interrupt their run.

### User stories

- As a player, I want to type the code accurately and quickly.
- As a player who is behind, I want to target an opponent and interrupt their progress.
- As a player receiving a message, I want to reply before time runs out and keep my progress.
- As a player, I want to see everyone's progress so I can choose whom to target.

### Requirements

- Show the code to type, including the remaining characters for the current line.
- Send completed lines to the server for validation and update player progress.
- End the game when a player completes the snippet; show the winner and scores.
- Show each player's progress in a live progress board.
- Let players choose an opponent and send a randomly selected, predefined message.
- Show incoming-message notifications and a reply countdown.
- Let the recipient choose from multiple replies.
- Preserve progress after a correct, timely reply. An incorrect or late reply rolls progress back by one line when possible.

### Roles

1. **Jiri:** server-side game loop, WebSockets, code validation, code snippet library, and reply timers.
2. **Anja:** split-screen interface, code editor, key validation, and live progress bars.
3. **Neha:** messenger, incoming notifications, multiple-choice replies, progress updates, live progress bars, and sabotage message library.

## Play

1. Open the app and create a game instance with 2–4 user IDs separated by semicolons, for example `alice; bob`.
2. Each player opens the instance link and joins using one of those IDs.
3. Players mark themselves ready. Start the game once everyone is ready.
4. Type the displayed code. Completed lines are checked as you go.
5. Open **Messages**, choose an opponent, and type the displayed prompt exactly to send a sabotage message. Copy and paste are disabled in the prompt field.
6. If you receive a message, open it from the notification or the Messages button and choose a reply before the timer expires.
7. Finish the snippet first to win.

## Run locally

Requirements: JDK 21 and sbt 2.0.11. The first build may need network access to download the pinned Scala and webapp library dependencies.

```bash
sbt compile
sbt run
```

Open [http://localhost:8080](http://localhost:8080) and select **Rage code**. The `run` task compiles the app, builds the fast Scala.js client, copies it into the JVM app's static resources, and starts the web server.

To create the deployment assembly:

```bash
sbt packageForDeployment
```

## Configuration and content

The app configuration is at [`apps/jvm/src/main/resources/www/static/ul2026app111/app-config.json`](apps/jvm/src/main/resources/www/static/ul2026app111/app-config.json). It defines player limits, challenge duration, UI labels, and sabotage templates. Each template contains a prompt, reply options, and a zero-based `correctResponseId`. Keep that ID within the options array.

Code snippets live in `apps/jvm/src/main/resources/www/static/ul2026app111/textN.txt`. The selector reads `codeSnippetsNum` from `app-config.json` and expects numbered files from `text0.txt` through `text{codeSnippetsNum - 1}.txt`. Update the count whenever snippets are added or removed.

The UI stylesheet is `apps/jvm/src/main/resources/www/static/ul2026app111/ui.css`.

## Project structure

- `apps/shared`: game events, state and view types, and WebSocket wire formats.
- `apps/jvm`: server entry point, state machine, configuration loading, and static app resources.
- `apps/js`: browser entry point, editor panel, messenger panel, scoreboard, and UI coordination.
- `mockups`: visual references for the editor, messenger, and lobby.

## Mockups

![Main editor and incoming alert](mockups/app1.png)

![Messenger window](mockups/app2.png)

![Lobby and game screen](mockups/app3.png)
