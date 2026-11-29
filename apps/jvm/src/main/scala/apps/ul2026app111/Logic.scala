package apps.ul2026app111

import cs214.webapp.server.{StateMachine}
import cs214.webapp.*
import scala.util.Try
import scala.util.Success
import apps.ul2026app111.Phase
import apps.ul2026app111.Phase.MainMenu
class Logic extends StateMachine[Event, State, View] {

  override def appInfo: AppInfo = AppInfo(
    id = "ul2026app111",
    name = "Rage code",
    description =
      "Test your typing speed with your friends and infuriate them by interrupting their progress. Make sure to always reply in time!",
    year = 2026
  )

  // Debug option for starting in-game instead of main menu
  val DEBUG_START_INGAME = true
  // Debug option for using short mock text instead of the proper implementation
  val DEBUG_USE_MOCK_TEXT = false
  override def wire: AppWire[Event, View] = Wire

  override def init(clients: Seq[UserId]): State = if DEBUG_START_INGAME then
    newInGameState(clients, DEBUG_USE_MOCK_TEXT)
  else mainMenuState(clients)

  def processMainMenuEvent(
      ready: Map[String, Boolean],
      event: MainMenuEvent,
      userId: UserId
  ): Try[Seq[Action[State]]] =
    Try {
      event match
        case MainMenuEvent.StartGame =>
          Seq(Action.Render(newInGameState(ready.keys.toSeq)))
        case MainMenuEvent.ChangeReadyStatus(isReady) =>
          Seq(
            Action.Render(Phase.MainMenu(ready = ready + ((userId, isReady))))
          )
    }
  def processInGameEvent(
      playerData: Map[String, PlayerData],
      globalData: GlobalData,
      event: InGameEvent,
      userId: UserId
  ): Try[Seq[Action[State]]] =
    Try {
      event match
        case InGameEvent.CodeLineSubmit(line) =>
          val currentLine = playerData(userId).currentLine
          if globalData.text(currentLine) == line then
            if currentLine == globalData.text.length - 1 then
              Seq(Action.Render(Phase.GameOver(userId, globalData.progress)))
            else
              val newPlayerData = playerData + ((
                userId,
                playerData(userId).copy(currentLine = currentLine + 1)
              ))
              val newGlobalData = globalData.copy(progress =
                globalData.progress + ((
                  userId,
                  globalData.progress(userId) + line.length()
                ))
              )
              Seq(
                Action.Render(
                  Phase.InGame(
                    playerData = newPlayerData,
                    globalData = newGlobalData
                  )
                )
              )
          else Seq()
        case InGameEvent.ChallengeAttempt(target, msgId, msgLine)   => ???
        case InGameEvent.ChallengeResponse(challengeId, responseId) => ???
    }
  def processGameOverEvent(
      winner: UserId,
      scores: Map[UserId, Int],
      event: GameOverEvent,
      userId: UserId
  ): Try[Seq[Action[State]]] =
    Try {
      event match
        case GameOverEvent.PlayAgain =>
          Seq(Action.Render(mainMenuState(scores.keys.toSeq)))
    }

  override def transition(
      state: State
  )(userId: UserId, event: Event): Try[Seq[Action[State]]] =
    Try {
      (state, event) match
        case (Phase.MainMenu(ready), Event.MainMenu(ev)) =>
          processMainMenuEvent(ready, ev, userId).get
        case (Phase.InGame(playerData, globalData), Event.InGame(ev)) =>
          processInGameEvent(playerData, globalData, ev, userId).get
        case (Phase.GameOver(winner, scores), Event.GameOver(ev)) =>
          processGameOverEvent(winner, scores, ev, userId).get
        case _ =>
          throw AppException(
            "Cannot produce this event during current game phase"
          )
    }

  override def project(state: State)(userId: UserId): View =
    state match
      case Phase.MainMenu(ready)                => PhaseView.MainMenu(ready)
      case Phase.InGame(playerData, globalData) =>
        PhaseView.InGame(playerData(userId), globalData)
      case Phase.GameOver(winner, scores) => PhaseView.GameOver(winner, scores)

}
