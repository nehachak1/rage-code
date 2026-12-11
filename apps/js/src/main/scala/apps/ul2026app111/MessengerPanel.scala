package apps.ul2026app111

import cs214.webapp.UserId
import org.scalajs.dom.{Event as DomEvent, HTMLButtonElement, HTMLTextAreaElement, HTMLElement}
import scalatags.JsDom.all.*
import scala.util.Random

class MessengerPanel(
    userId: UserId,
    sendEvent: apps.ul2026app111.Event => Unit,
    editorPanel: EditorPanel
):

  private var selectedTarget: Option[UserId] = None
  private var messageDraft = ""
  private var selectedTemplate: Option[Int] = None
  private var nextChallengeId = Random.nextInt(Int.MaxValue)

  private def label(config: AppConfigView, key: String): String =
    config.labels.getOrElse(key, throw IllegalStateException(s"Missing UI label: $key"))

  private def formatLabel(config: AppConfigView, key: String, values: (String, String)*): String =
    values.foldLeft(label(config, key)) { case (text, (name, value)) =>
      text.replace(s"{$name}", value)
    }

  private def setClass(element: HTMLElement, className: String, enabled: Boolean): Unit =
    if enabled then element.classList.add(className)
    else element.classList.remove(className)

  private def windowFrame(
      title: String,
      content: Frag,
      config: AppConfigView,
      incomingMessage: Boolean,
      maximized: Boolean,
      minimized: Boolean,
      taskbar: Frag,
      onMinimize: () => Unit,
      onToggleMaximized: () => Unit
  ): Frag =
    val windowClasses =
      List(
        Some("messenger-window"),
        Option.when(maximized)("is-maximized"),
        Option.when(minimized)("is-minimized")
      ).flatten.mkString(" ")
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
              button(cls := "window-control", label(config, "minimizeButton"), onclick := { () => onMinimize() }),
              button(cls := "window-control", label(config, "maximizeButton"), onclick := { () => onToggleMaximized() }),
              button(cls := "window-control", label(config, "closeButton"), onclick := { () => onMinimize() })
            )
          ),
          div(cls := "messenger-content", content)
        ),
        taskbar
      )
    )

  private def renderDraftColors(draft: String, prompt: String, caretPos: Int =0): Frag =
    val matchingCount = draft.zip(prompt).takeWhile((a, b) => a == b).length
    val correctPart = draft.take(matchingCount)
    val wrongPart = draft.drop(matchingCount)
    val remainingPart = prompt.drop(draft.length)
    val clampedCaret = caretPos.max(0).min(draft.length)
    val caretSpan = span(cls:= "sabotage-caret")

    if clampedCaret <= matchingCount then
      frag(
        span(cls := "char-correct", correctPart.take(clampedCaret)),
        caretSpan,
        span(cls := "char-correct", correctPart.drop(clampedCaret)),
        if wrongPart.nonEmpty then span(cls := "char-wrong", wrongPart) else frag(),
        span(cls := "char-ghost", remainingPart)
      )
    else
      val wrongIdx = clampedCaret - matchingCount
      frag(
        span(cls := "char-correct", correctPart),
        if wrongIdx > 0 then span(cls := "char-wrong", wrongPart.take(wrongIdx)) else frag(),
        caretSpan,
        if wrongIdx < wrongPart.length then span(cls := "char-wrong", wrongPart.drop(wrongIdx)) else frag(),
        span(cls := "char-ghost", remainingPart)
      )

  private def syncOverlay(ta: HTMLTextAreaElement, prompt: String): Unit =
    Option(org.scalajs.dom.document.getElementById("sabotage-draft-overlay")).foreach { el =>
      el.innerHTML = ""
      el.appendChild(renderDraftColors(ta.value, prompt, ta.selectionStart).render)
      el.asInstanceOf[HTMLElement].scrollTop = ta.scrollTop
      el.asInstanceOf[HTMLElement].scrollLeft = ta.scrollLeft
    }

  def render(
      playerData: PlayerDataView,
      globalData: GlobalData,
      config: AppConfigView,
      maximized: Boolean,
      minimized: Boolean,
      taskbar: Frag,
      onMinimize: () => Unit,
      onToggleMaximized: () => Unit
  ): Frag =
    val players = globalData.progress.keys.toSeq.filterNot(_ == userId)
    if selectedTarget.isEmpty && players.nonEmpty then selectedTarget = Some(players.head)
    val chosenTarget = selectedTarget.filter(players.contains).orElse(players.headOption)
    val templateIndex = selectedTemplate.getOrElse {
      val selected = Random.nextInt(config.templates.length)
      selectedTemplate = Some(selected)
      selected
    }
    val incoming = playerData.challenges.headOption

    val playerRows = players.zipWithIndex.map { (player, index) =>
      val isSelected = chosenTarget.contains(player)
      val isIncomingSender = incoming.exists(_.sender == player)
      val percent = ScoreboardPanel.progressPercent(globalData.progress(player), globalData.text)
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
          if isIncomingSender then label(config, "incomingPlayerMarker")
          else if isSelected then label(config, "selectedPlayerMarker")
          else s"$percent${label(config, "percentSuffix")}"
        ),
        onclick := { () =>
          selectedTarget = Some(player)
          players.zipWithIndex.foreach { (listedPlayer, rowIndex) =>
            val selected = listedPlayer == player
            Option(org.scalajs.dom.document.getElementById(s"target-row-$rowIndex"))
              .foreach(element => setClass(element.asInstanceOf[HTMLElement], "is-selected", selected))
            Option(org.scalajs.dom.document.getElementById(s"target-badge-$rowIndex"))
              .foreach(_.textContent =
                if selected then label(config, "selectedPlayerMarker")
                else s"${ScoreboardPanel.progressPercent(globalData.progress(listedPlayer), globalData.text)}${label(config, "percentSuffix")}"
              )
          }
          Option(org.scalajs.dom.document.getElementById("target-info"))
            .foreach(_.textContent = formatLabel(
              config,
              "targetSelected",
              "player" -> player,
              "percent" -> s"$percent${label(config, "percentSuffix")}"
            ))
          Option(org.scalajs.dom.document.getElementById("send-sabotage"))
            .foreach(_.asInstanceOf[HTMLButtonElement].disabled =
              messageDraft != config.templates(templateIndex).prompt)
        }
      )
    }

    val targetInfo: Frag = chosenTarget match
      case Some(player) =>
        val percent = ScoreboardPanel.progressPercent(globalData.progress(player), globalData.text)
        frag(
          label(config, "targetInfo"),
          b(player),
          formatLabel(
            config,
            "targetInfoSuffix",
            "percent" -> s"$percent${label(config, "percentSuffix")}"
          )
        )
      case None => frag(label(config, "noOtherPlayer"))

    val messageContent: Frag = incoming match
      case Some(challenge) =>
        val startingSeconds = math.ceil(config.challengeDurationMillis.toDouble / 1000).toInt
        div(
          cls := "message-content incoming-message",
          div(
            cls := "message-bubble",
            div(cls := "message-sender", formatLabel(config, "senderSays", "sender" -> challenge.sender)),
            div(cls := "message-body", challenge.message)
          ),
          div(
            cls := "reply-options",
            challenge.options.zipWithIndex.map { (answer, index) =>
              button(
                cls := "reply-option",
                formatLabel(config, "option", "index" -> (index + 1).toString, "answer" -> answer),
                onclick := { () =>
                  editorPanel.clearCurrentInput()
                  sendEvent(Event.InGame(InGameEvent.ChallengeResponse(challenge.messageId, index)))
                }
              )
            }
          ),
          div(
            cls := "challenge-deadline",
            label(config, "timeoutPrefix"),
            span(id := "challenge-countdown", cls := "challenge-countdown", startingSeconds.toString),
            label(config, "secondsLeft")
          )
        )
      case None if playerData.hasPendingOutgoingChallenge =>
        div(
          cls := "message-content",
          div(cls := "pending-challenge", label(config, "pendingChallenge"))
        )
      case None =>
        val template = config.templates(templateIndex)
        val liveTextarea = Option(org.scalajs.dom.document.getElementById("sabotage-draft"))
          .map(_.asInstanceOf[HTMLTextAreaElement])
        val liveDraft = liveTextarea.map(_.value).getOrElse(messageDraft)
        val liveCaret = liveTextarea.map(_.selectionStart).getOrElse(liveDraft.length)
        messageDraft = liveDraft

        val sendButtonClick = onclick := { () =>
          chosenTarget.foreach { player =>
            nextChallengeId += 1
            sendEvent(Event.InGame(
              InGameEvent.ChallengeAttempt(player, nextChallengeId, messageDraft.trim)
            ))
            messageDraft = ""
            selectedTemplate = Some(Random.nextInt(config.templates.length))
            val nextPrompt = config.templates(selectedTemplate.get).prompt
            Option(org.scalajs.dom.document.getElementById("sabotage-draft-overlay")).foreach { el =>
              el.innerHTML = ""
              el.appendChild(renderDraftColors("", nextPrompt).render)
              el.asInstanceOf[HTMLElement].scrollTop = 0
              el.asInstanceOf[HTMLElement].scrollLeft = 0
            }
            Option(org.scalajs.dom.document.getElementById("sabotage-draft")).foreach { el =>
              val ta = el.asInstanceOf[HTMLTextAreaElement]
              ta.value = ""
              ta.textContent = ""
            }
            Option(org.scalajs.dom.document.getElementById("send-sabotage"))
              .foreach(_.asInstanceOf[HTMLButtonElement].disabled = true)
          }
        }
        val sendButton =
          if liveDraft != template.prompt || chosenTarget.isEmpty then
            button(
              disabled := true,
              id := "send-sabotage",
              cls := "send-button",
              label(config, "sendButton"),
              sendButtonClick
            )
          else
            button(
              id := "send-sabotage",
              cls := "send-button",
              label(config, "sendButton"),
              sendButtonClick
            )
        div(
          cls := "message-content",
          div(id := "target-info", cls := "target-info", targetInfo),
          div(
            cls := "send-panel",
            div(cls := "send-label", label(config, "sendPrompt")),
            div(
              cls := "send-input-row",
              div(
                cls := "sabotage-editor-box",
                div(
                  id := "sabotage-draft-overlay",
                  cls := "sabotage-draft-overlay",
                  renderDraftColors(messageDraft, template.prompt, liveCaret)
                ),
              textarea(
                id := "sabotage-draft",
                cls := "sabotage-draft",
                oncopy := { (e: DomEvent) => e.preventDefault() },
                oncut := { (e: DomEvent) => e.preventDefault() },
                onpaste := { (e: DomEvent) => e.preventDefault() },
                oninput := { (e: DomEvent) =>
                  val ta = e.target.asInstanceOf[HTMLTextAreaElement]
                  messageDraft = ta.value
                  Option(org.scalajs.dom.document.getElementById("send-sabotage"))
                    .foreach(_.asInstanceOf[HTMLButtonElement].disabled = messageDraft != template.prompt)
                  syncOverlay(ta, template.prompt)
                  },
                  onkeyup := { (e: DomEvent) =>
                    syncOverlay(e.target.asInstanceOf[HTMLTextAreaElement], template.prompt)
                  },
                  onclick := { (e: DomEvent) =>
                    syncOverlay(e.target.asInstanceOf[HTMLTextAreaElement], template.prompt)
                  },
                  onselect := { (e: DomEvent) =>
                    syncOverlay(e.target.asInstanceOf[HTMLTextAreaElement], template.prompt)
                  },
                  onfocus := { (e: DomEvent) =>
                    syncOverlay(e.target.asInstanceOf[HTMLTextAreaElement], template.prompt)
                  },
                  onscroll := { (e: DomEvent) =>
                    syncOverlay(e.target.asInstanceOf[HTMLTextAreaElement], template.prompt)
                  },
                  liveDraft
                )
              ),
            sendButton
          )
        )
      )

    val title = formatLabel(
      config,
      "windowTitle",
      "app" -> label(config, "appTitle"),
      "state" -> label(config, if incoming.nonEmpty then "incomingTitle" else "sendTitle")
    )
    val content = div(
      cls := "messenger-columns",
      div(
        cls := "player-list",
        div(cls := "player-list-heading", label(config, "onlinePlayers")),
        playerRows
      ),
      messageContent,
      if incoming.isEmpty then
        ScoreboardPanel.render(userId, globalData.progress, globalData.text, config)
      else frag()
    )

    windowFrame(
      title,
      content,
      config = config,
      incomingMessage = incoming.isDefined,
      maximized = maximized,
      minimized = minimized,
      taskbar = taskbar,
      onMinimize = onMinimize,
      onToggleMaximized = onToggleMaximized
    )
