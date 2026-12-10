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

  /** Builds a fresh game state for distinct players within the configured limits.
    * Every player's line and score start at zero, and all players share one
    * newly selected snippet.
    */
  def newInGameState(players: Seq[UserId], config: AppConfig = AppConfigLoader.config): State =
    require(players.distinct.size == players.size, "Players must be unique")
    require(players.size >= config.minimumPlayers, "Not enough players")
    require(players.size <= config.maximumPlayers, "Too many players")
    Phase.InGame(
      players.map((_, PlayerData(List(), 0))).toMap,
      GlobalData(
        players.map((_, 0)).toMap,
        codeSnippetSelector.nextSnippet
      ),
      config
    ) ensuring {
      case Phase.InGame(playerData, globalData, _) =>
        playerData.keySet == players.toSet &&
          globalData.progress.keySet == players.toSet &&
          playerData.values.forall(_.currentLine == 0) &&
          globalData.progress.values.forall(_ == 0)
    }

  /** Creates a lobby with every connected player initially not ready. */
  def mainMenuState(players: Seq[UserId], config: AppConfig): State =
    require(players.distinct.size == players.size, "Players must be unique")
    require(players.size >= config.minimumPlayers, "Not enough players")
    require(players.size <= config.maximumPlayers, "Too many players")
    Phase.MainMenu(players.map((_, false)).toMap, config) ensuring {
      case Phase.MainMenu(ready, _) => ready.keySet == players.toSet && ready.values.forall(!_)
    }

  /** Initializes a lobby for the clients supplied by the webapp framework. */
  override def init(clients: Seq[UserId]): State = mainMenuState(clients, AppConfigLoader.config)


  /** Applies lobby readiness and start requests. Starting is allowed only
    * when the player count is valid and every connected player is ready.
    */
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
            !ready.values.forall(identity) //all players must be ready
          then throw AppException(config.labels("errorStartRequirements"))
          Seq(Action.Render(newInGameState(ready.keys.toSeq, config)))
        case MainMenuEvent.ChangeReadyStatus(isReady) =>
          Seq(Action.Render(Phase.MainMenu(ready = ready + ((userId, isReady)), config = config)))
    }
  /** Applies typing and sabotage events to an active game. Correct complete
    * lines advance one player's line index and score; incorrect lines leave
    * the state unchanged. Challenge resolution is centralized below so both
    * replies and timeout events follow the same deadline and penalty rules.
    */
  def processInGameEvent(
      playerData: Map[String, PlayerData],
      globalData: GlobalData,
      config: AppConfig,
      event: InGameEvent,
      userId: UserId
  ): Try[Seq[Action[State]]] =
    Try {
    require(playerData.contains(userId), "Player must exist in the game state")
    event match
      case InGameEvent.CodeLineSubmit(submittedLine) => 
        val currentLineIndex = playerData(userId).currentLine
        if !(currentLineIndex >= 0 && currentLineIndex < globalData.text.length) then 
          throw AppException("Current line must be within the code snippet")

        if globalData.text(currentLineIndex) == submittedLine then
          val updatedProgress =
            globalData.progress + ((userId, globalData.progress(userId) + submittedLine.length))
          if currentLineIndex == globalData.text.length - 1 then //player has completed the last line, the game ends
            Seq(Action.Render(Phase.GameOver(userId, updatedProgress, config)))
          else 
            val newPlayerData = playerData + ((userId, playerData(userId).copy(currentLine = currentLineIndex + 1)))
            val newGlobalData = globalData.copy(progress = updatedProgress)
            Seq(Action.Render(Phase.InGame(playerData = newPlayerData, globalData = newGlobalData, config = config)))
        else
          Seq()
      case InGameEvent.ChallengeAttempt(target, msgId, msgLine) =>
        if playerData.values.exists(_.challenges.exists(_.sender == userId)) then
          throw AppException(config.labels("errorPendingChallenge"))
        val template = config.templates.find(_.prompt == msgLine.trim)
          .getOrElse(throw AppException(config.labels("errorInvalidPrompt")))
        if target == userId || !playerData.contains(target) then // the sender cannot target themselves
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

  /** Subtracts a nonnegative loss when `cond` is true, clamping at zero.
    * This is used for both line indexes and displayed progress so a penalty
    * at the beginning of a game cannot produce negative values.
    */
  private def reduceValue(cond: Boolean, currentValue: Int, lostValue: Int): Int =
    require(currentValue >= 0, "Current value must be nonnegative")
    require(lostValue >= 0, "Lost value must be nonnegative")
    if cond then math.max(0, currentValue - lostValue) else currentValue
      .ensuring(result => result >= 0 && (!cond || result == math.max(0, currentValue - lostValue)),
        "Result must be nonnegative and apply the requested loss")

  /** Resolves one of the recipient's challenges. Unknown or early timeout
    * events are ignored. A correct on-time reply preserves progress; an
    * incorrect or late reply removes the challenge and rolls back one line,
    * with both the line index and score clamped at zero.
    */
  private def resolveChallenge(
      playerData: Map[UserId, PlayerData],
      globalData: GlobalData,
      config: AppConfig,
      userId: UserId,
      challengeId: Int,
      responseId: Int
  ): Seq[Action[State]] =
    require(playerData.contains(userId), "Player must exist in the game state")
    val currentPlayerData = playerData(userId)
    currentPlayerData.challenges.find(_.messageId == challengeId) match
      case None => Seq()
      case Some(challenge) =>
        val now = System.currentTimeMillis()
        if responseId < 0 && now < challenge.timeDue.getTime then return Seq() // Ignore timeout events that arrive before the challenge deadline.
        val answeredInTime = now <= challenge.timeDue.getTime
        val answeredCorrectly = answeredInTime && responseId == challenge.correctResponseId
        val updatedCurrentLine = reduceValue(!answeredCorrectly, currentPlayerData.currentLine, 1) // incorrect/late answer is penalized by removing 1 line (if user is not on first line) 
        val updatedPlayerProgress = reduceValue(!answeredCorrectly, globalData.progress(userId), // also lose progress on the scoreboard
         if currentPlayerData.currentLine == 0 then 0 else globalData.text(currentPlayerData.currentLine - 1).length)

        val remaining = currentPlayerData.challenges.filterNot(_.messageId == challengeId) //remove current resloved challenge
        val updatedPlayer = currentPlayerData.copy(challenges = remaining, currentLine = updatedCurrentLine)
        val updatedPlayers = playerData + ((userId, updatedPlayer))
        val updatedProgress = globalData.progress + ((userId, updatedPlayerProgress))
        Seq(Action.Render(Phase.InGame(updatedPlayers, globalData.copy(progress = updatedProgress), config)))
          .ensuring { actions =>
            actions.size == 1 && (actions.head match
              case Action.Render(Phase.InGame(nextPlayers, nextGlobalData, _)) =>
                !nextPlayers(userId).challenges.exists(_.messageId == challengeId) &&
                  nextPlayers(userId).currentLine >= 0 &&
                  nextGlobalData.progress.values.forall(_ >= 0)
              case _ => false)
          }
  /** Returns the players to the lobby after a game ends, preserving their IDs. */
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

  /** Routes each event only to the handler for the current phase. Events for
    * a different phase fail with the configured invalid-event error.
    */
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

  /** Creates a client-specific view. In-game projections expose only the
    * requesting player's challenges, never challenge answer keys.
    */
  override def project(state: State)(userId: UserId): View =
    state match
      case Phase.MainMenu(ready, config) => 
        require(ready.contains(userId), "Player must exist in the game state")
        PhaseView.MainMenu(ready, toConfigView(config))
      case Phase.InGame(playerData, globalData, config) =>
        require(playerData.contains(userId), "Player must exist in the game state")
        val privatePlayerData = playerData(userId)
        val playerDataView = PlayerDataView(
          challenges = privatePlayerData.challenges.map(challenge => ChallengeView(
            sender = challenge.sender,
            target = challenge.target,
            messageId = challenge.messageId,
            message = challenge.message,
            options = challenge.options,
            timeDue = challenge.timeDue
          )),
          currentLine = privatePlayerData.currentLine,
          hasPendingOutgoingChallenge = playerData.values.exists(_.challenges.exists(_.sender == userId))
        )
        PhaseView.InGame(playerDataView, globalData, toConfigView(config))
      case Phase.GameOver(winner, scores, config) =>
        require(scores.contains(userId), "Player must exist in the game state")
        PhaseView.GameOver(winner, scores, toConfigView(config))

  /** Removes server-only answer keys while preparing configuration for clients. */
  private def toConfigView(config: AppConfig): AppConfigView =
    AppConfigView(
      appName = config.appName,
      appDescription = config.appDescription,
      year = config.year,
      challengeDurationMillis = config.challengeDurationMillis,
      minimumPlayers = config.minimumPlayers,
      maximumPlayers = config.maximumPlayers,
      codeSnippetsNum = config.codeSnippetsNum,
      clockUpdateIntervalMillis = config.clockUpdateIntervalMillis,
      countdownUpdateIntervalMillis = config.countdownUpdateIntervalMillis,
      templates = config.templates.map(template => SabotageTemplateView(template.prompt, template.options)),
      labels = config.labels
    )

}
