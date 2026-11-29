package apps.ul2026app111

import cs214.webapp.UserId
import java.util.Date


enum InGameEvent:
    case CodeLineSubmit(line: String)
    case ChallengeAttempt(target: UserId, msgId: Int, msgLine: String)
    case ChallengeResponse(challengeId: Int, responseId: Int)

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

case class PlayerData(
    challenges: List[Challenge],
    currentLine: Int
    // TODO current challenge for others
)

case class GlobalData(
    progress: Map[UserId, Int],
    text: List[String],
    //TODO challenge selection
)

enum PhaseView:
    case MainMenu(ready: Map[UserId, Boolean])
    case InGame(playerData: PlayerData, globalData: GlobalData)
    case GameOver(winner: UserId, scores: Map[UserId, Int])
    


enum Phase:
    case MainMenu(ready: Map[UserId, Boolean])
    case InGame(playerData: Map[UserId, PlayerData], globalData: GlobalData)
    case GameOver(winner: UserId, scores: Map[UserId, Int])

type State = Phase
type View = PhaseView