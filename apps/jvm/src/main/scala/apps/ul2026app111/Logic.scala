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
    name = AppConfigLoader.config.appName,
    description = AppConfigLoader.config.appDescription,
    year = AppConfigLoader.config.year
  )

  override def wire: AppWire[Event, View] = Wire 

  val codeSnippetSelector = CodeSnippetSelector(AppConfigLoader.config.codeSnippetsNum)

  def newInGameState(players: Seq[UserId], config: AppConfig = AppConfigLoader.config): State =
    Phase.InGame(
      players.map((_, PlayerData(List(), 0))).toMap,
      GlobalData(
        players.map((_, 0)).toMap,
        codeSnippetSelector.nextSnippet
      ),
      config
    )
  def mainMenuState(players: Seq[UserId], config: AppConfig): State =
    Phase.MainMenu(players.map((_, false)).toMap, config)

  override def init(clients: Seq[UserId]): State = mainMenuState(clients, AppConfigLoader.config)


  def processMainMenuEvent(
      ready: Map[String, Boolean],
      config: AppConfig,
      event: MainMenuEvent,
      userId: UserId
  ): Try[Seq[Action[State]]] =
    Try {
      event match
        case MainMenuEvent.StartGame =>
          val playerCount = ready.size
          if playerCount < config.minimumPlayers || playerCount > config.maximumPlayers ||
            !ready.values.forall(identity)
          then throw AppException(config.labels("errorStartRequirements"))
          Seq(Action.Render(newInGameState(ready.keys.toSeq, config)))
        case MainMenuEvent.ChangeReadyStatus(isReady) =>
          Seq(Action.Render(Phase.MainMenu(ready = ready + ((userId, isReady)), config = config)))
    }
  def processInGameEvent(
      playerData: Map[String, PlayerData],
      globalData: GlobalData,
      config: AppConfig,
      event: InGameEvent,
      userId: UserId
  ): Try[Seq[Action[State]]] =
    Try {
    event match
      case InGameEvent.CodeLineSubmit(line) => 
        val currentLine = playerData(userId).currentLine
        if currentLine < globalData.text.length && globalData.text(currentLine) == line then
          val updatedProgress =
            globalData.progress + ((userId, globalData.progress(userId) + line.length))
          if currentLine == globalData.text.length - 1 then
            Seq(Action.Render(Phase.GameOver(userId, updatedProgress, config)))
          else 
            val newPlayerData = playerData + ((userId, playerData(userId).copy(currentLine = currentLine + 1)))
            val newGlobalData = globalData.copy(progress = updatedProgress)
            Seq(Action.Render(Phase.InGame(playerData = newPlayerData, globalData = newGlobalData, config = config)))
        else
          Seq()
      case InGameEvent.ChallengeAttempt(target, msgId, msgLine) =>
        val template = config.templates.find(_.prompt == msgLine.trim)
          .getOrElse(throw AppException(config.labels("errorInvalidPrompt")))
        if target == userId || !playerData.contains(target) then
          throw AppException(config.labels("errorInvalidTarget"))
        val challenge = Challenge(
          sender = userId,
          target = target,
          messageId = msgId,
          message = template.prompt,
          options = template.options,
          correctResponseId = template.correctResponseId,
          timeDue = new Date(System.currentTimeMillis() + config.challengeDurationMillis)
        )
        val targetData = playerData(target)
        val updatedPlayers = playerData + ((target, targetData.copy(challenges = challenge :: targetData.challenges)))
        Seq(Action.Render(Phase.InGame(updatedPlayers, globalData, config)))
      case InGameEvent.ChallengeResponse(challengeId, responseId) =>
        resolveChallenge(playerData, globalData, config, userId, challengeId, responseId)
      case InGameEvent.ChallengeTimeout(challengeId) =>
        resolveChallenge(playerData, globalData, config, userId, challengeId, -1)
    }

  private def resolveChallenge(
      playerData: Map[UserId, PlayerData],
      globalData: GlobalData,
      config: AppConfig,
      userId: UserId,
      challengeId: Int,
      responseId: Int
  ): Seq[Action[State]] =
    val current = playerData(userId)
    current.challenges.find(_.messageId == challengeId) match
      case None => Seq()
      case Some(challenge) =>
        val now = System.currentTimeMillis()
        if responseId < 0 && now < challenge.timeDue.getTime then return Seq()
        val remaining = current.challenges.filterNot(_.messageId == challengeId)
        val answeredInTime = now <= challenge.timeDue.getTime
        val answeredCorrectly = answeredInTime && responseId == challenge.correctResponseId
        val updatedCurrentLine =
          if answeredCorrectly then current.currentLine
          else math.max(0, current.currentLine - 1)
        val lostProgress =
          if answeredCorrectly || current.currentLine == 0 then 0
          else globalData.text(current.currentLine - 1).length
        val updatedPlayer = current.copy(challenges = remaining, currentLine = updatedCurrentLine)
        val updatedPlayers = playerData + ((userId, updatedPlayer))
        val updatedProgress =
          globalData.progress + ((userId, math.max(0, globalData.progress(userId) - lostProgress)))
        Seq(Action.Render(Phase.InGame(updatedPlayers, globalData.copy(progress = updatedProgress), config)))
  def processGameOverEvent(
      winner: UserId,
      scores: Map[UserId, Int],
      config: AppConfig,
      event: GameOverEvent,
      userId: UserId
  ): Try[Seq[Action[State]]] =
    Try {
    event match
      case GameOverEvent.PlayAgain => Seq(Action.Render(mainMenuState(scores.keys.toSeq, config)))
    }

  override def transition(
      state: State
  )(userId: UserId, event: Event): Try[Seq[Action[State]]] =
    Try {
      (state, event) match
        case (Phase.MainMenu(ready, config), Event.MainMenu(ev)) =>
          processMainMenuEvent(ready, config, ev, userId).get
        case (Phase.InGame(playerData, globalData, config), Event.InGame(ev)) =>
          processInGameEvent(playerData, globalData, config, ev, userId).get
        case (Phase.GameOver(winner, scores, config), Event.GameOver(ev)) =>
          processGameOverEvent(winner, scores, config, ev, userId).get
        case _ =>
          val config = state match
            case Phase.MainMenu(_, appConfig) => appConfig
            case Phase.InGame(_, _, appConfig) => appConfig
            case Phase.GameOver(_, _, appConfig) => appConfig
          throw AppException(config.labels("errorInvalidEvent"))
    }

  override def project(state: State)(userId: UserId): View =
    state match
      case Phase.MainMenu(ready, config) => PhaseView.MainMenu(ready, config)
      case Phase.InGame(playerData, globalData, config) =>
        PhaseView.InGame(playerData(userId), globalData, config)
      case Phase.GameOver(winner, scores, config) => PhaseView.GameOver(winner, scores, config)

}
