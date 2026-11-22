package apps.ul2026app111

import cs214.webapp.UserId
import java.util.Date



enum Event:
    case CodeLineSubmit(line: String)
    case ChallengeAttempt(target: UserId, msgId: Int, msgLine: String)
    case ChallengeResponse(challengeId: Int, responseId: Int)
    case StartGame
    case PlayAgain

case class Challenge(
    timeDue: Date
    // TODO challenge definition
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
    case MainMenu
    case InGame(playerData: PlayerData, globalData: GlobalData)
    case GameOver(winner: UserId, scores: Map[UserId, Int])
    


enum Phase:
    case MainMenu
    case InGame(playerData: Map[UserId, PlayerData], globalData: GlobalData)
    case GameOver(winner: UserId, scores: Map[UserId, Int])

type State = Phase
type View = PhaseView