package apps.ul2026app111

import scala.io.Source
import scala.util.Using

/**
 * Singleton for loading config file stored int the config path and filling the AppConfig struct 
 * The config file should be a json and contain all the required fields
 * 
 *  @throws IllegalStateException when stored values are invalid
 */
object AppConfigLoader:
  private val defaultConfigPath = "/www/static/ul2026app111/app-config.json"
  private val requiredLabels = Set(
    "clockAm", "clockPm", "you", "youLead", "leadSuffix", "percentSuffix",
    "targetSelected", "targetInfo", "targetInfoSuffix", "noOtherPlayer", "senderSays",
    "option", "timeoutPrefix", "secondsLeft", "windowTitle", "sendPrompt", "inputPlaceholder",
    "sendButton", "appTitle", "incomingTitle", "sendTitle", "onlinePlayers", "progress",
    "startButton", "editorButton", "messagesButton", "messagesWithCount", "openMessages",
    "minimizeButton", "maximizeButton", "closeButton", "normalTitleIcon", "incomingTitleIcon",
    "incomingPlayerMarker", "selectedPlayerMarker", "gameOverTitle", "winner", "scoreEntry",
    "scoreSeparator", "playAgain", "mainMenu", "readyStatus", "readyButton", "startGameButton",
    "errorInvalidPrompt", "errorInvalidTarget", "errorInvalidEvent", "lobbyTitle",
    "lobbySubtitle", "lobbyPlayersHeading", "lobbyConnectedCount", "lobbyYouTag",
    "lobbyReady", "lobbyNotReady", "lobbyWaitingForPlayers", "lobbyTooManyPlayers",
    "lobbyWaitingForReady", "lobbyEveryoneReady", "lobbyReadyCount", "lobbyRequirements",
    "lobbyBrandMark", "lobbyStatusIcon", "notReadyButton", "errorStartRequirements"
  )

  val config: AppConfig = loadConfigFromPath(defaultConfigPath)

  def loadConfigFromPath(configPath: String) =  
    val configStream = Option(getClass.getResourceAsStream(configPath))
      .getOrElse(throw IllegalStateException(s"App configuration not found: $configPath"))
    val contents = Using.resource(Source.fromInputStream(configStream))(_.mkString)
    val json = ujson.read(contents)
    val templates = json("templates").arr.toList.map { template =>
      val options = template("options").arr.map(_.str).toList
      val correctResponseId = template("correctResponseId").num.toInt
      if options.isEmpty || correctResponseId < 0 || correctResponseId >= options.length then
        throw IllegalStateException("App configuration contains an invalid sabotage template")
      SabotageTemplate(template("prompt").str, options, correctResponseId)
    }
    val durationMillis = json("challengeDurationMillis").num.toInt
    val codeSnippetsNum = json("codeSnippetsNum").num.toInt
    val minimumPlayers = json("minimumPlayers").num.toInt
    val maximumPlayers = json("maximumPlayers").num.toInt
    val clockUpdateIntervalMillis = json("clockUpdateIntervalMillis").num.toInt
    val countdownUpdateIntervalMillis = json("countdownUpdateIntervalMillis").num.toInt
    val labels = json("labels").obj.map { case (key, value) => key -> value.str }.toMap
    val missingLabels = requiredLabels -- labels.keySet
    if templates.isEmpty then throw IllegalStateException("App configuration must define sabotage templates")
    if durationMillis <= 0 then throw IllegalStateException("Challenge duration must be positive")
    if codeSnippetsNum <= 0 then
      throw IllegalStateException("Must have at least one code snippet defined")
    if minimumPlayers <= 0 || maximumPlayers < minimumPlayers then
      throw IllegalStateException("Configured player limits are invalid")
    if clockUpdateIntervalMillis <= 0 || countdownUpdateIntervalMillis <= 0 then
      throw IllegalStateException("UI update intervals must be positive")
    if missingLabels.nonEmpty then
      throw IllegalStateException(s"App configuration is missing UI labels: ${missingLabels.toSeq.sorted.mkString(", ")}")

    AppConfig(
      appName = json("appName").str,
      appDescription = json("appDescription").str,
      year = json("year").num.toInt,
      challengeDurationMillis = durationMillis,
      minimumPlayers = minimumPlayers,
      maximumPlayers = maximumPlayers,
      codeSnippetsNum = codeSnippetsNum,
      clockUpdateIntervalMillis = clockUpdateIntervalMillis,
      countdownUpdateIntervalMillis = countdownUpdateIntervalMillis,
      templates = templates,
      labels = labels
    )
