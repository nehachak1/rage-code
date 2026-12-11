package apps.ul2026app111

import scala.scalajs.js.annotation.JSExportTopLevel
import cs214.webapp.*
import cs214.webapp.client.*
import cs214.webapp.client.graphics.{IncrementalUI, WebClientAppInstance}
import scalatags.JsDom.all.*
import org.scalajs.dom.{HTMLLinkElement, HTMLElement}
import scala.scalajs.js

@JSExportTopLevel("ul2026app111")
object UI extends WSClientApp:

  def appId: String = "ul2026app111"
  def uiId: String = "html"

  private def ensureStylesheet(): Unit =
    if org.scalajs.dom.document.getElementById("ul2026app111-stylesheet") == null then
      val stylesheet = org.scalajs.dom.document.createElement("link").asInstanceOf[HTMLLinkElement]
      stylesheet.id = "ul2026app111-stylesheet"
      stylesheet.rel = "stylesheet"
      stylesheet.href = "/static/ul2026app111/ui.css"
      org.scalajs.dom.document.head.appendChild(stylesheet)

  def init(userId: UserId, sendMessage: ujson.Value => Unit, target: Target): ClientAppInstance =
    ensureStylesheet()
    Instance(userId, sendMessage, target)

class Instance(userId: UserId, sendMessage: ujson.Value => Unit, target: Target)
  extends WebClientAppInstance[Event, View](userId, sendMessage, target), IncrementalUI:

  private var scheduledChallenge: Option[Int] = None
  private var challengeTimeout: Option[Int] = None
  private var countdownInterval: Option[Int] = None
  private var clockInterval: Option[Int] = None
  private var maximized = false
  private var minimized = false
  private var startMenuVisible = false
  private val editorPanel = new EditorPanel(userId, sendEvent)
  private val messengerPanel = new MessengerPanel(userId, sendEvent, editorPanel)
  private var showMessenger = false
  private var lastInGameView: Option[(PlayerDataView, GlobalData, AppConfigView)] = None

  private def label(config: AppConfigView, key: String): String =
    config.labels.getOrElse(key, throw IllegalStateException(s"Missing UI label: $key"))

  private def formatLabel(config: AppConfigView, key: String, values: (String, String)*): String =
    values.foldLeft(label(config, key)) { case (text, (name, value)) =>
      text.replace(s"{$name}", value)
    }

  private def setClass(element: HTMLElement, className: String, enabled: Boolean): Unit =
    if enabled then element.classList.add(className)
    else element.classList.remove(className)

  private def clockText(config: AppConfigView): String =
    val now = new js.Date()
    val hour24 = now.getHours().toInt
    val hour12 = if hour24 % 12 == 0 then 12 else hour24 % 12
    val minute = now.getMinutes().toInt
    val meridiem = if hour24 < 12 then label(config, "clockAm") else label(config, "clockPm")
    f"$hour12:$minute%02d $meridiem%s"

  private def ensureClock(config: AppConfigView): Unit =
    if clockInterval.isEmpty then
      clockInterval = Some(org.scalajs.dom.window.setInterval(
        () =>
          Option(org.scalajs.dom.document.getElementById("desktop-clock"))
            .foreach(_.textContent = clockText(config)),
        config.clockUpdateIntervalMillis
      ))

  private def setMinimized(): Unit =
    Option(org.scalajs.dom.document.getElementById("messenger-window"))
      .foreach { element =>
        val window = element.asInstanceOf[HTMLElement]
        setClass(window, "is-minimized", true)
        setClass(window, "is-maximized", false)
      }
    maximized = false
    minimized = true
    switchApp(false)

  private def restoreWindow(): Unit =
    Option(org.scalajs.dom.document.getElementById("messenger-window"))
      .foreach { element =>
        val window = element.asInstanceOf[HTMLElement]
        setClass(window, "is-minimized", false)
        setClass(window, "is-maximized", false)
      }
    maximized = false
    minimized = false

  private def toggleMaximized(): Unit =
    Option(org.scalajs.dom.document.getElementById("messenger-window"))
      .foreach(element => setClass(element.asInstanceOf[HTMLElement], "is-maximized", !maximized))
    maximized = !maximized
    minimized = false

  private def toggleStartMenu(): Unit =
    startMenuVisible = !startMenuVisible
    Option(org.scalajs.dom.document.getElementById("start-menu"))
      .foreach(element => setClass(element.asInstanceOf[HTMLElement], "is-open", startMenuVisible))

  private def closeStartMenu(): Unit =
    startMenuVisible = false
    restoreWindow()
    Option(org.scalajs.dom.document.getElementById("start-menu"))
      .foreach(element => setClass(element.asInstanceOf[HTMLElement], "is-open", false))

  private def clearChallengeTimers(): Unit =
    challengeTimeout.foreach(org.scalajs.dom.window.clearTimeout(_))
    countdownInterval.foreach(org.scalajs.dom.window.clearInterval(_))
    challengeTimeout = None
    countdownInterval = None
    scheduledChallenge = None

  private def scheduleChallengeTimeout(challenge: ChallengeView, config: AppConfigView): Unit =
    if scheduledChallenge != Some(challenge.messageId) then
      clearChallengeTimers()
      scheduledChallenge = Some(challenge.messageId)
      val remaining = math.max(0, challenge.timeDue.getTime - System.currentTimeMillis()).toInt
      challengeTimeout = Some(org.scalajs.dom.window.setTimeout(
        () => {
          editorPanel.clearCurrentInput()
          sendEvent(Event.InGame(InGameEvent.ChallengeTimeout(challenge.messageId)))
        },
        remaining
      ))
      countdownInterval = Some(org.scalajs.dom.window.setInterval(
        () =>
          val seconds = math.max(0, math.ceil(
            (challenge.timeDue.getTime - System.currentTimeMillis()).toDouble / 1000
          ).toInt)
          Option(org.scalajs.dom.document.getElementById("challenge-countdown"))
            .foreach(_.textContent = seconds.toString),
        config.countdownUpdateIntervalMillis
      ))

  private def switchApp(openMessenger: Boolean): Unit =
    showMessenger = openMessenger
    startMenuVisible = false
    if openMessenger then restoreWindow()
    lastInGameView.foreach{ case (pData, gData, cfg)=>
      Option(org.scalajs.dom.document.getElementById("ingame-root")).foreach {root =>
        root.innerHTML= ""
        root.appendChild(renderInGame(pData, gData, cfg).render)
      }
    }
    if !openMessenger then editorPanel.focusEditor()


  private def renderTaskbar(
        config: AppConfigView,
        isEditorActive: Boolean,
        challenges: List[ChallengeView],
        onEditorClick: () => Unit,
        onMessagesClick: () => Unit
    ): Frag =
      val messageCount = challenges.length
      val messagesLabel =
        if messageCount > 0 then
          formatLabel(config, "messagesWithCount", "count" -> messageCount.toString)
        else
          label(config, "messagesButton")

      val remainingSeconds = challenges.headOption.map { c =>
        math.max(0, math.ceil((c.timeDue.getTime - System.currentTimeMillis()).toDouble / 1000).toInt)
      }

      val trayContent = remainingSeconds match
        case Some(secs) =>
          div(
            cls := "taskbar-warning-tray",
            span(s"${label(config, "incomingTitleIcon")} "),
            span(id := "challenge-countdown", secs.toString)
          )
        case None =>
          div(id := "desktop-clock", cls := "desktop-clock", clockText(config))

      val editorTabClasses =
        if isEditorActive then "editor-tab is-active" else "editor-tab"

      val messagesTabClasses =
        List(
          Some("messages-tab"),
          Option.when(!isEditorActive)("is-active"),
          Option.when(messageCount > 0)("has-alert")
        ).flatten.mkString(" ")

      div(
        cls := "taskbar",
        button(
          cls := "taskbar-button",
          label(config, "startButton"),
          onclick := { () => toggleStartMenu() }
        ),
        button(
          cls := editorTabClasses,
          label(config, "editorButton"),
          onclick := { () => onEditorClick() }
        ),
        button(
          cls := messagesTabClasses,
          messagesLabel,
          onclick := { () => onMessagesClick() }
        ),
        trayContent,
        div(
          id := "start-menu",
          cls := (if startMenuVisible then "start-menu is-open" else "start-menu"),
          button(
            cls := "start-menu-button",
            label(config, "openMessages"),
            onclick := { () =>
              closeStartMenu()
              switchApp(true)
            }
          )
        )
      )

  private def renderInGame(
        playerData: PlayerDataView,
        globalData: GlobalData,
        config: AppConfigView
    ): Frag =
      val isFirstRender = lastInGameView.isEmpty
      lastInGameView = Some((playerData, globalData, config))
      ensureClock(config)

      playerData.challenges.headOption match
        case Some(challenge) => scheduleChallengeTimeout(challenge, config)
        case None => clearChallengeTimers()

      if isFirstRender && !showMessenger then
        org.scalajs.dom.window.setTimeout(() => editorPanel.focusEditor(), 0)

      val taskbar = renderTaskbar(
        config = config,
        isEditorActive = !showMessenger,
        challenges = playerData.challenges,
        onEditorClick = () => if showMessenger then switchApp(false) else editorPanel.focusEditor(),
        onMessagesClick = () => if showMessenger then restoreWindow() else switchApp(true)
      )

      if showMessenger then
        messengerPanel.render(
          playerData = playerData,
          globalData = globalData,
          config = config,
          maximized = maximized,
          minimized = minimized,
          taskbar = taskbar,
          onMinimize = () => setMinimized(),
          onToggleMaximized = () => toggleMaximized()
        )
      else
        editorPanel.render(
          playerData = playerData,
          globalData = globalData,
          config = config,
          taskbar = taskbar,
          onOpenMessenger = () => switchApp(true)
        )



  override protected def render(userId: UserId, view: View): Frag =
    view match
      case PhaseView.InGame(playerData, globalData, config) =>
        div(id:= "ingame-root", renderInGame(playerData, globalData, config))
      case PhaseView.GameOver(winner, scores, config) =>
        showMessenger = false
        lastInGameView = None
        editorPanel.reset()
        clearChallengeTimers()

        val isWinner = winner == userId
        val rankedScores = scores.toSeq.sortBy{ case (_,score) => -score}
        div(
          cls := "lobby-page",
          div(
            cls:= "lobby-window",
            div(
              cls:= "lobby-titlebar",
              span(formatLabel(
                config,
                "windowTitle",
                "app" -> label(config,"appTitle"),
                "state" -> label(config, "gameOverTitle")
                )
              )
            ),
            div(
              cls:= "game-over-screen",
              div(
                cls := (if isWinner then "winner-banner is-winner" else "winner-banner"),
                h1(label(config, "gameOverTitle")),
                h2(
                  cls := "winner-heading",
                  span(formatLabel(config, "winner", "winner" -> winner)),
                  if isWinner then frag (" ", span(cls:= "lobby-you-tag", label(config, "lobbyYouTag"))) else frag()
              ),
              div(
                cls:= "final-scores",
                rankedScores.zipWithIndex.map{ case ((player, score), rank) =>
                  div(
                    cls:= (if player == winner then "final-score-row is-top" else "final-score-row"),
                    span(cls:= "score-rank", s"#${rank + 1}"),
                    span(
                      cls:= "score-name",
                      formatLabel(config, "scoreEntry", "player" -> player, "score" -> score.toString),
                      if player == userId then span (" ",cls:= "lobby-you-tag", label(config, "lobbyYouTag")) else frag()
                    )
                  )
                }
              ),
              div(
                cls:= "lobby-actions",
                button(
                  cls := "lobby-start-button",
                  label(config, "playAgain"),
                  onclick := {() =>
                    sendEvent(Event.GameOver(GameOverEvent.PlayAgain))
                  }
                )
              )
            )
          )
        )
      )
      case PhaseView.MainMenu(ready, config) =>
        showMessenger = false
        lastInGameView = None
        editorPanel.reset()
        val orderedPlayers = ready.toSeq.sortBy(_._1)
        val currentUserReady = ready.getOrElse(userId, false)
        val readyCount = ready.values.count(identity)
        val canStart =
          ready.size >= config.minimumPlayers &&
            ready.size <= config.maximumPlayers &&
            ready.values.forall(identity)
        val startButton =
          if canStart then
            button(
              cls := "lobby-start-button",
              label(config, "startGameButton"),
              onclick := { () => sendEvent(Event.MainMenu(MainMenuEvent.StartGame)) }
            )
          else
            button(
              disabled := true,
              cls := "lobby-start-button",
              label(config, "startGameButton"),
              onclick := { () => sendEvent(Event.MainMenu(MainMenuEvent.StartGame)) }
            )
        val lobbyStatus =
          if ready.size < config.minimumPlayers then
            formatLabel(config, "lobbyWaitingForPlayers", "minimum" -> config.minimumPlayers.toString)
          else if ready.size > config.maximumPlayers then label(config, "lobbyTooManyPlayers")
          else if canStart then label(config, "lobbyEveryoneReady")
          else label(config, "lobbyWaitingForReady")
        div(
          cls := "lobby-page",
          div(
            cls := "lobby-window",
            div(
              cls := "lobby-titlebar",
              span(formatLabel(
                config,
                "windowTitle",
                "app" -> label(config, "appTitle"),
                "state" -> label(config, "lobbyTitle")
              ))
            ),
            div(
              cls := "lobby-content",
              div(
                cls := "lobby-heading",
                div(cls := "lobby-brand-mark", label(config, "lobbyBrandMark")),
                div(
                  h1(label(config, "lobbyTitle")),
                  p(label(config, "lobbySubtitle"))
                )
              ),
              div(
                cls := "lobby-roster",
                div(
                  cls := "lobby-roster-heading",
                  b(label(config, "lobbyPlayersHeading")),
                  span(formatLabel(config, "lobbyConnectedCount", "count" -> ready.size.toString))
                ),
                div(
                  cls := "lobby-player-grid",
                  orderedPlayers.map { (player, isReady) =>
                    val isCurrentUser = player == userId
                    val playerParts = player.trim.split("\\s+").filter(_.nonEmpty)
                    val initials =
                      if playerParts.length > 1 then
                        s"${playerParts.head.take(1)}${playerParts.last.take(1)}".toUpperCase
                      else s"${player.take(1)}${player.takeRight(1)}".toUpperCase
                    val playerClasses =
                      List(
                        Some("lobby-player-card"),
                        Option.when(isCurrentUser)("is-current")
                      ).flatten.mkString(" ")
                    div(
                      cls := playerClasses,
                      div(cls := "lobby-avatar", initials),
                      div(
                        cls := "lobby-player-details",
                        div(
                          cls := "lobby-player-name",
                          span(player),
                          if isCurrentUser then span(cls := "lobby-you-tag", label(config, "lobbyYouTag"))
                          else frag()
                        ),
                        div(
                          cls := (if isReady then "lobby-player-status is-ready" else "lobby-player-status is-not-ready"),
                          label(config, if isReady then "lobbyReady" else "lobbyNotReady")
                        )
                      )
                    )
                  }
                )
              ),
              div(
                cls := "lobby-requirements",
                label(config, "lobbyRequirements")
                  .replace("{minimum}", config.minimumPlayers.toString)
                  .replace("{maximum}", config.maximumPlayers.toString)
              ),
              div(
                cls := (if canStart then "lobby-status is-all-ready" else "lobby-status"),
                span(label(config, "lobbyStatusIcon")),
                span(lobbyStatus),
                span(formatLabel(
                  config,
                  "lobbyReadyCount",
                  "ready" -> readyCount.toString,
                  "total" -> ready.size.toString
                ))
              ),
              div(
                cls := "lobby-actions",
                button(
                  cls := (if currentUserReady then "lobby-ready-button is-ready" else "lobby-ready-button"),
                  label(config, if currentUserReady then "notReadyButton" else "readyButton"),
                  onclick := { () =>
                    sendEvent(Event.MainMenu(MainMenuEvent.ChangeReadyStatus(!currentUserReady)))
                  }
                ),
                startButton
              )
            )
          )
        )

  override val wire: AppWire[Event, View] = Wire
