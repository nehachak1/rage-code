package apps.ul2026app111

import cs214.webapp.server.{StateMachine}
import cs214.webapp.*
import scala.util.Try
import scala.util.Success
import java.util.Date
import apps.ul2026app111.Phase
import apps.ul2026app111.Phase.MainMenu
class Logic extends StateMachine[Event, State, View] {

  override def appInfo: AppInfo = AppInfo(
    id = "ul2026app111",
    name = "Rage code",
    description = "Test your typing speed with your friends and infuriate them by interrupting their progress. Make sure to always reply in time!",
    year = 2026
  )

  override def wire: AppWire[Event, View] = Wire 


  def newInGameState(players: Seq[UserId]): State = 
    Phase.InGame(players.map((_, PlayerData(List(), 0))).toMap, GlobalData(players.map((_, 0)).toMap, 
    //TODO replace hardcoded data with random code snippet selection
    List(
      "a",
      "b",
      "c"
    )))
  def mainMenuState(players: Seq[UserId]): State = 
    Phase.MainMenu(players.map((_, false)).toMap)

  //TODO initialize game in Main Menu when it is ready
  override def init(clients: Seq[UserId]): State = newInGameState(clients)


  def processMainMenuEvent(ready: Map[String, Boolean], event: MainMenuEvent, userId: UserId): Try[Seq[Action[State]]] =
    Try {
      event match
        case MainMenuEvent.StartGame => Seq(Action.Render(newInGameState(ready.keys.toSeq)))
        case MainMenuEvent.ChangeReadyStatus(isReady) => Seq(Action.Render(Phase.MainMenu(ready = ready + ((userId, isReady)))))
    }
  def processInGameEvent(playerData: Map[String, PlayerData], globalData: GlobalData, event: InGameEvent, userId: UserId): Try[Seq[Action[State]]] =
    Try {
    event match
      case InGameEvent.CodeLineSubmit(line) => 
        val currentLine = playerData(userId).currentLine
        if globalData.text(currentLine) == line then
          if currentLine == globalData.text.length - 1 then
            Seq(Action.Render(Phase.GameOver(userId, globalData.progress)))
          else 
            val newPlayerData = playerData + ((userId, playerData(userId).copy(currentLine = currentLine + 1)))
            val newGlobalData = globalData.copy(progress = globalData.progress + ((userId, globalData.progress(userId) + line.length())))
            Seq(Action.Render(Phase.InGame(playerData = newPlayerData, globalData = newGlobalData)))
        else
          Seq()
      case InGameEvent.ChallengeAttempt(target, msgId, msgLine) =>
        val options = List(
          "Let us grab sandwiches at 12:30!",
          "Are you crazy? I have so much work I might as well eat my keyboard.",
          "I already ate breakfast, thanks."
        )
        val challenge = Challenge(
          sender = userId,
          target = target,
          messageId = msgId,
          message = msgLine,
          options = options,
          correctResponseId = 1,
          timeDue = new Date(System.currentTimeMillis() + 10000)
        )
        val targetData = playerData(target)
        val updatedPlayers = playerData + ((target, targetData.copy(challenges = challenge :: targetData.challenges)))
        Seq(Action.Render(Phase.InGame(updatedPlayers, globalData)))
      case InGameEvent.ChallengeResponse(challengeId, responseId) =>
        val current = playerData(userId)
        val challenge = current.challenges.find(_.messageId == challengeId)
        val remaining = current.challenges.filterNot(_.messageId == challengeId)
        val updatedData = challenge match
          case Some(c) if c.correctResponseId == responseId => current.copy(challenges = remaining)
          case Some(_) => current.copy(challenges = remaining, currentLine = math.max(0, current.currentLine - 1))
          case None => current
        Seq(Action.Render(Phase.InGame(playerData + ((userId, updatedData)), globalData)))
    }
  def processGameOverEvent(winner: UserId, scores: Map[UserId, Int], event: GameOverEvent, userId: UserId): Try[Seq[Action[State]]] =
    Try {
    event match
      case GameOverEvent.PlayAgain => Seq(Action.Render(mainMenuState(scores.keys.toSeq)))
    }
    
  override def transition(state: State)(userId: UserId, event: Event): Try[Seq[Action[State]]] = 
    Try {
      (state, event) match
        case (Phase.MainMenu(ready), Event.MainMenu(ev)) => processMainMenuEvent(ready, ev, userId).get
        case (Phase.InGame(playerData, globalData), Event.InGame(ev)) => processInGameEvent(playerData, globalData, ev, userId).get
        case (Phase.GameOver(winner, scores), Event.GameOver(ev)) => processGameOverEvent(winner, scores, ev, userId).get
        case _ => throw AppException("Cannot produce this event during current game phase")
    }

  override def project(state: State)(userId: UserId): View = 
     state match
      case Phase.MainMenu(ready) => PhaseView.MainMenu(ready)
      case Phase.InGame(playerData, globalData) => PhaseView.InGame(playerData(userId), globalData)
      case Phase.GameOver(winner, scores) => PhaseView.GameOver(winner, scores)
      
}

