package apps.ul2026app111

import cs214.webapp.UserId
import java.util.Date

enum InGameEvent:
  case CodeLineSubmit(line: String)
  case ChallengeAttempt(target: UserId, msgId: Int, msgLine: String)
  case ChallengeResponse(challengeId: Int, responseId: Int)
  case ChallengeTimeout(challengeId: Int)

enum MainMenuEvent:
  case StartGame
  case ChangeReadyStatus(ready: Boolean)

enum GameOverEvent:
  case PlayAgain

enum Event:
  case MainMenu(ev: MainMenuEvent)
  case InGame(ev: InGameEvent)
  case GameOver(ev: GameOverEvent)

case class Challenge(
    sender: UserId,
    target: UserId,
    messageId: Int,
    message: String,
    options: List[String],
    correctResponseId: Int,
    timeDue: Date
)

case class SabotageTemplate(
    prompt: String,
    options: List[String],
    correctResponseId: Int
)

case class AppConfig(
    appName: String,
    appDescription: String,
    year: Int,
    challengeDurationMillis: Int,
    minimumPlayers: Int,
    maximumPlayers: Int,
    clockUpdateIntervalMillis: Int,
    countdownUpdateIntervalMillis: Int,
    templates: List[SabotageTemplate],
    labels: Map[String, String]
)

case class PlayerData(
    challenges: List[Challenge],
    currentLine: Int
    // TODO current challenge for others
)

case class GlobalData(
    progress: Map[UserId, Int],
    text: List[String]
    // TODO challenge selection
)

enum PhaseView:
  case MainMenu(ready: Map[UserId, Boolean], config: AppConfig)
  case InGame(playerData: PlayerData, globalData: GlobalData, config: AppConfig)
  case GameOver(winner: UserId, scores: Map[UserId, Int], config: AppConfig)

enum Phase:
  case MainMenu(ready: Map[UserId, Boolean], config: AppConfig)
  case InGame(playerData: Map[UserId, PlayerData], globalData: GlobalData, config: AppConfig)
  case GameOver(winner: UserId, scores: Map[UserId, Int], config: AppConfig)

type State = Phase
type View = PhaseView
