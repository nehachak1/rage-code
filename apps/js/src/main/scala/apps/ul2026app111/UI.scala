package apps.ul2026app111

import scala.scalajs.js.annotation.JSExportTopLevel
import cs214.webapp.*
import cs214.webapp.client.*
import cs214.webapp.client.graphics.{IncrementalUI, WebClientAppInstance}
import scalatags.JsDom.all.*
import org.scalajs.dom.{HTMLButtonElement, HTMLLinkElement, HTMLTextAreaElement, HTMLElement}
import scala.util.Random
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
      stylesheet.href = "/static/ul2026app111/messenger.css"
      org.scalajs.dom.document.head.appendChild(stylesheet)

  def init(userId: UserId, sendMessage: ujson.Value => Unit, target: Target): ClientAppInstance =
    ensureStylesheet()
    Instance(userId, sendMessage, target)

class Instance(userId: UserId, sendMessage: ujson.Value => Unit, target: Target)
  extends WebClientAppInstance[Event, View](userId, sendMessage, target), IncrementalUI:

  private var selectedTarget: Option[UserId] = None
  private var messageDraft = ""
  private var selectedTemplate: Option[Int] = None
  private var nextChallengeId = Random.nextInt(Int.MaxValue)
  private var scheduledChallenge: Option[Int] = None
  private var challengeTimeout: Option[Int] = None
  private var countdownInterval: Option[Int] = None
  private var clockInterval: Option[Int] = None
  private var maximized = false
  private var minimized = false
  private var startMenuVisible = false
  private val editorPanel = new EditorPanel(userId, sendEvent)
  private var showMessenger = false
  private var lastInGameView: Option[(PlayerData, GlobalData, AppConfig)] = None

  private def label(config: AppConfig, key: String): String =
    config.labels.getOrElse(key, throw IllegalStateException(s"Missing UI label: $key"))

  private def formatLabel(config: AppConfig, key: String, values: (String, String)*): String =
    values.foldLeft(label(config, key)) { case (text, (name, value)) =>
      text.replace(s"{$name}", value)
    }

  private def setClass(element: HTMLElement, className: String, enabled: Boolean): Unit =
    if enabled then element.classList.add(className)
    else element.classList.remove(className)

  private def clockText(config: AppConfig): String =
    val now = new js.Date()
    val hour24 = now.getHours().toInt
    val hour12 = if hour24 % 12 == 0 then 12 else hour24 % 12
    val minute = now.getMinutes().toInt
    val meridiem = if hour24 < 12 then label(config, "clockAm") else label(config, "clockPm")
    f"$hour12:$minute%02d $meridiem%s"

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

  private def progressPercent(progress: Int, text: List[String]): Int =
    val totalCharacters = math.max(1, text.map(_.length).sum)
    (progress * 100 / totalCharacters).max(0).min(100)

  private def scoreRows(progress: Map[UserId, Int], text: List[String], config: AppConfig): Frag =
    val rankedPlayers = progress.keys.toSeq.sortBy(player => -progress(player))
    val leader = rankedPlayers.headOption.filter(player => progress(player) > 0)
    div(
      cls := "scoreboard",
      rankedPlayers.map { player =>
        val percent = progressPercent(progress(player), text)
        val labelText =
          if player == userId then
            if leader.contains(player) then label(config, "youLead") else label(config, "you")
          else if leader.contains(player) then s"$player (${label(config, "leadSuffix")})"
          else player
        div(
          cls := "score-player",
          div(
            cls := "score-label-row",
            span(labelText),
            span(s"$percent${label(config, "percentSuffix")}")
          ),
          div(cls := "score-track", div(cls := "score-fill", style := s"--progress-width: $percent%"))
        )
      }
    )

  private def clearChallengeTimers(): Unit =
    challengeTimeout.foreach(org.scalajs.dom.window.clearTimeout(_))
    countdownInterval.foreach(org.scalajs.dom.window.clearInterval(_))
    challengeTimeout = None
    countdownInterval = None
    scheduledChallenge = None

  private def scheduleChallengeTimeout(challenge: Challenge, config: AppConfig): Unit =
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

  private def windowFrame(
      title: String,
      content: Frag,
      messageCount: Int,
      config: AppConfig,
      incomingMessage: Boolean
  ): Frag =
    if clockInterval.isEmpty then
      clockInterval = Some(org.scalajs.dom.window.setInterval(
        () =>
          Option(org.scalajs.dom.document.getElementById("desktop-clock"))
            .foreach(_.textContent = clockText(config)),
        config.clockUpdateIntervalMillis
      ))
    val windowClasses =
      List(
        Some("messenger-window"),
        Option.when(maximized)("is-maximized"),
        Option.when(minimized)("is-minimized")
      ).flatten.mkString(" ")
    val messagesLabel =
      if messageCount > 0 then formatLabel(config, "messagesWithCount", "count" -> messageCount.toString)
      else label(config, "messagesButton")
    div(
      id := "messenger-window",
      cls := windowClasses,
      div(
        cls := "messenger-window-inner",
        div(
          cls := "messenger-main",
          div(
            cls := (if incomingMessage then "messenger-titlebar is-incoming" else "messenger-titlebar is-send"),
            div(
              cls := "window-title",
              span(if incomingMessage then label(config, "incomingTitleIcon") else label(config, "normalTitleIcon")),
              title
            ),
            div(
              cls := "window-controls",
              button(
                cls := "window-control",
                label(config, "minimizeButton"),
                onclick := { () => setMinimized() }
              ),
              button(
                cls := "window-control",
                label(config, "maximizeButton"),
                onclick := { () => toggleMaximized() }
              ),
              button(
                cls := "window-control",
                label(config, "closeButton"),
                onclick := { () => setMinimized() }
              )
            )
          ),
          div(cls := "messenger-content", content)
        ),
        div(
          cls := "taskbar",
          button(
            cls := "taskbar-button",
            label(config, "startButton"),
            onclick := { () => toggleStartMenu() }
          ),
          button(
            cls:= "editor-tab",
            label(config, "editorButton"),
            onclick := {() => switchApp(false)}
          ),
          button(
            cls := "messages-tab",
            messagesLabel,
            onclick := { () => restoreWindow() }
          ),
          div(id := "desktop-clock", cls := "desktop-clock", clockText(config)),
          div(
            id := "start-menu",
            cls := (if startMenuVisible then "start-menu is-open" else "start-menu"),
            button(
              cls := "start-menu-button",
              label(config, "openMessages"),
              onclick := { () =>
                startMenuVisible = false
                restoreWindow()
                Option(org.scalajs.dom.document.getElementById("start-menu"))
                  .foreach(element => setClass(element.asInstanceOf[HTMLElement], "is-open", false))
              }
            )
          )
        )
      )
    )

  private def messenger(playerData: PlayerData, globalData: GlobalData, config: AppConfig): Frag =
    val labels = config
    val players = globalData.progress.keys.toSeq.filterNot(_ == userId)
    if selectedTarget.isEmpty && players.nonEmpty then selectedTarget = Some(players.head)
    val chosenTarget = selectedTarget.filter(players.contains).orElse(players.headOption)
    val templateIndex = selectedTemplate.getOrElse {
      val selected = Random.nextInt(config.templates.length)
      selectedTemplate = Some(selected)
      selected
    }
    val incoming = playerData.challenges.headOption
    incoming match
      case Some(challenge) => scheduleChallengeTimeout(challenge, config)
      case None => clearChallengeTimers()

    val playerRows = players.zipWithIndex.map { (player, index) =>
      val isSelected = chosenTarget.contains(player)
      val isIncomingSender = incoming.exists(_.sender == player)
      val percent = progressPercent(globalData.progress(player), globalData.text)
      val rowClasses =
        List(
          Some("player-row"),
          Option.when(isSelected)("is-selected"),
          Option.when(isIncomingSender)("is-incoming")
        ).flatten.mkString(" ")
      button(
        id := s"target-row-$index",
        cls := rowClasses,
        span(player),
        span(
          id := s"target-badge-$index",
          if isIncomingSender then label(labels, "incomingPlayerMarker")
          else if isSelected then label(labels, "selectedPlayerMarker")
          else s"$percent${label(labels, "percentSuffix")}"
        ),
        onclick := { () =>
          selectedTarget = Some(player)
          players.zipWithIndex.foreach { (listedPlayer, rowIndex) =>
            val selected = listedPlayer == player
            Option(org.scalajs.dom.document.getElementById(s"target-row-$rowIndex"))
              .foreach(element =>
                setClass(element.asInstanceOf[HTMLElement], "is-selected", selected)
              )
            Option(org.scalajs.dom.document.getElementById(s"target-badge-$rowIndex"))
              .foreach(_.textContent =
                if selected then label(labels, "selectedPlayerMarker")
                else s"${progressPercent(globalData.progress(listedPlayer), globalData.text)}${label(labels, "percentSuffix")}"
              )
          }
          Option(org.scalajs.dom.document.getElementById("target-info"))
            .foreach(_.textContent = formatLabel(
              labels,
              "targetSelected",
              "player" -> player,
              "percent" -> s"$percent${label(labels, "percentSuffix")}"
            ))
          Option(org.scalajs.dom.document.getElementById("send-sabotage"))
            .foreach(_.asInstanceOf[HTMLButtonElement].disabled =
              messageDraft != config.templates(templateIndex).prompt)
        }
      )
    }

    val targetInfo: Frag = chosenTarget match
      case Some(player) =>
        val percent = progressPercent(globalData.progress(player), globalData.text)
        frag(
          label(labels, "targetInfo"),
          b(player),
          formatLabel(
            labels,
            "targetInfoSuffix",
            "percent" -> s"$percent${label(labels, "percentSuffix")}"
          )
        )
      case None => frag(label(labels, "noOtherPlayer"))

    val messageContent: Frag = incoming match
      case Some(challenge) =>
        val startingSeconds = math.ceil(config.challengeDurationMillis.toDouble / 1000).toInt
        div(
          cls := "message-content incoming-message",
          div(
            cls := "message-bubble",
            div(cls := "message-sender", formatLabel(labels, "senderSays", "sender" -> challenge.sender)),
            div(cls := "message-body", challenge.message)
          ),
          div(
            cls := "reply-options",
            challenge.options.zipWithIndex.map { (answer, index) =>
              button(
                cls := "reply-option",
                formatLabel(labels, "option", "index" -> (index + 1).toString, "answer" -> answer),
                onclick := { () =>
                  if index != challenge.correctResponseId then 
                    editorPanel.clearCurrentInput()
                  sendEvent(Event.InGame(InGameEvent.ChallengeResponse(challenge.messageId, index)))
                }
              )
            }
          ),
          div(
            cls := "challenge-deadline",
            label(labels, "timeoutPrefix"),
            span(id := "challenge-countdown", cls := "challenge-countdown", startingSeconds.toString),
            label(labels, "secondsLeft")
          )
        )
      case None =>
        val template = config.templates(templateIndex)
        val sendButtonClick = onclick := { () =>
          chosenTarget.foreach { player =>
            nextChallengeId += 1
            sendEvent(Event.InGame(
              InGameEvent.ChallengeAttempt(player, nextChallengeId, messageDraft.trim)
            ))
            messageDraft = ""
            selectedTemplate = Some(Random.nextInt(config.templates.length))
            Option(org.scalajs.dom.document.getElementById("sabotage-draft"))
              .foreach(_.asInstanceOf[HTMLTextAreaElement].value = "")
            Option(org.scalajs.dom.document.getElementById("sabotage-prompt"))
              .foreach(_.textContent = config.templates(selectedTemplate.get).prompt)
            Option(org.scalajs.dom.document.getElementById("send-sabotage"))
              .foreach(_.asInstanceOf[HTMLButtonElement].disabled = true)
          }
        }
        val sendButton =
          if messageDraft != template.prompt || chosenTarget.isEmpty then
            button(
              disabled := true,
              id := "send-sabotage",
              cls := "send-button",
              label(labels, "sendButton"),
              sendButtonClick
            )
          else
            button(
              id := "send-sabotage",
              cls := "send-button",
              label(labels, "sendButton"),
              sendButtonClick
            )
        div(
          cls := "message-content",
          div(
            id := "target-info",
            cls := "target-info",
            targetInfo
          ),
          div(
            cls := "send-panel",
            div(cls := "send-label", label(labels, "sendPrompt")),
            div(id := "sabotage-prompt", cls := "sabotage-prompt", template.prompt),
            div(
              cls := "send-input-row",
              textarea(
                id := "sabotage-draft",
                cls := "sabotage-draft",
                value := messageDraft,
                placeholder := label(labels, "inputPlaceholder"),
                oninput := { (e: org.scalajs.dom.Event) =>
                  messageDraft = e.target.asInstanceOf[HTMLTextAreaElement].value
                  Option(org.scalajs.dom.document.getElementById("send-sabotage"))
                    .foreach(_.asInstanceOf[HTMLButtonElement].disabled = messageDraft != template.prompt)
                }
              ),
              sendButton
            )
          )
        )

    val title = formatLabel(
      labels,
      "windowTitle",
      "app" -> label(labels, "appTitle"),
      "state" -> label(labels, if incoming.nonEmpty then "incomingTitle" else "sendTitle")
    )
    windowFrame(
      title,
      div(
        cls := "messenger-columns",
        div(
          cls := "player-list",
          div(cls := "player-list-heading", label(labels, "onlinePlayers")),
          playerRows
        ),
        messageContent,
        if incoming.isEmpty then
          div(
            cls := "progress-panel",
            div(cls := "progress-heading", label(labels, "progress")),
            scoreRows(globalData.progress, globalData.text, labels)
          )
        else frag()
      ),
      playerData.challenges.length,
      labels,
      incoming.nonEmpty
    )

  private def switchApp(openMessenger: Boolean): Unit =
    showMessenger = openMessenger
    if openMessenger then restoreWindow()
    lastInGameView.foreach{ case (pData, gData, cfg)=>
      Option(org.scalajs.dom.document.getElementById("ingame-root")).foreach {root =>
        root.innerHTML= ""
        root.appendChild(renderInGame(pData, gData, cfg).render)
      }
    }
    if !openMessenger then editorPanel.focusEditor()

  private def renderInGame(playerData: PlayerData, globalData: GlobalData, config: AppConfig): Frag=
    val isFirstRender = lastInGameView.isEmpty
    lastInGameView = Some((playerData, globalData, config))
    playerData.challenges.headOption match
      case Some(challenge) => scheduleChallengeTimeout(challenge, config)
      case None => clearChallengeTimers()

    if isFirstRender && !showMessenger then
      org.scalajs.dom.window.setTimeout(()=> editorPanel.focusEditor(), 0)
    
    if showMessenger then 
      messenger(playerData, globalData, config)
    else 
      editorPanel.render(
        playerData = playerData,
        globalData = globalData,
        config = config,
        scoreBars = scoreRows(globalData.progress, globalData.text, config),
        clockText= clockText(config),
        onOpenMessenger = () => switchApp(true)
      )


  override protected def render(userId: UserId, view: View): Frag =
    view match
      case PhaseView.InGame(playerData, globalData, config) =>
        div(id:= "ingame-root", renderInGame(playerData, globalData, config))
        //messenger(playerData, globalData, config)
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
