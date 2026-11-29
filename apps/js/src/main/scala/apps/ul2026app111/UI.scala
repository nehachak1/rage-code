package apps.ul2026app111

import scala.scalajs.js.annotation.JSExportTopLevel
import cs214.webapp.*
import cs214.webapp.client.*
import cs214.webapp.client.graphics.WebClientAppInstance
import scalatags.JsDom.all.*
import org.scalajs.dom.HTMLInputElement
import org.scalajs.dom.KeyboardEvent
import org.scalajs.dom.HTMLTextAreaElement
@JSExportTopLevel("ul2026app111")
object UI extends WSClientApp:

  def appId: String = "ul2026app111"
  def uiId: String = "html"

  def init(userId: UserId, sendMessage: ujson.Value => Unit, target: Target): ClientAppInstance =
    Instance(userId, sendMessage, target)

class Instance(userId: UserId, sendMessage: ujson.Value => Unit, target: Target)
  extends WebClientAppInstance[Event, View](userId, sendMessage, target):

  private var selectedTarget: Option[UserId] = None
  private var draft = "bla bla copy this to send A Text"

  private def messenger(playerData: PlayerData, globalData: GlobalData) =
    val players = globalData.progress.keys.toSeq.filterNot(_ == userId)
    if selectedTarget.isEmpty && players.nonEmpty then selectedTarget = Some(players.head)
    val target = selectedTarget.filter(players.contains)
      .orElse(players.headOption)

    val progressRows = players.map { player =>
      val progress = globalData.progress(player)
      val isSelected = target.contains(player)
      div(
        cls := "messenger-player",
        style := (if isSelected then "background:#1a1aa6;color:white;" else ""),
        onclick := { () => selectedTarget = Some(player) },
        span(player),
        span(style := "float:right;font-weight:bold;", s"$progress%")
      )
    }

    val targetInfo = target match
      case Some(player) =>
        val progress = globalData.progress(player)
        s"Target selected: $player (Progress: $progress%) - Type the sabotage prompt accurately to disrupt their editor."
      case None => "No other player is available."

    val incoming = playerData.challenges.headOption

    val mainContent = incoming match
      case Some(challenge) =>
        div(
          style := "position:relative;width:100%;height:100%;background:#e7efff;",
          div(
            cls := "incoming-title",
            style := "height:34px;background:#bd0505;color:white;font-weight:bold;padding:12px 8px 0;box-sizing:border-box;",
            s"Sabotage Messenger 2000 - Incoming Message From ${challenge.sender}"
          ),
          div(
            style := "display:flex;height:calc(100% - 34px);",
            div(style := "width:23%;border-right:2px solid #777;background:#f6f6f6;padding:10px;",
              div(style := "font-weight:bold;margin-bottom:10px;", "Online Players"),
              progressRows
            ),
            div(
              style := "position:relative;width:77%;padding:24px 30px;box-sizing:border-box;",
              div(
                style := "display:inline-block;border:2px solid #02029e;border-radius:14px;padding:14px 18px;font-weight:bold;background:white;",
                div(style := "color:#02029e;font-size:14px;", s"${challenge.sender} says:"),
                div(challenge.message)
              ),
              div(
                style := "position:absolute;right:4%;bottom:110px;width:55%;",
                challenge.options.zipWithIndex.map { (answer, index) =>
                  button(
                    cls := "challenge-option",
                    style := "display:block;width:100%;margin:10px 0;padding:10px 12px;background:white;text-align:right;font-weight:bold;border:2px solid #555;border-radius:14px;",
                    s"Option ${index + 1}: $answer",
                    onclick := { () =>
                      sendEvent(Event.InGame(InGameEvent.ChallengeResponse(challenge.messageId, index)))
                    }
                  )
                }
              ),
              div(
                style := "position:absolute;left:4%;right:4%;bottom:28px;border:1px dashed red;text-align:center;padding:12px;font-size:20px;",
                "YOU HAVE ",
                span(style := "color:#bd0505;font-size:34px;font-weight:bold;", "10"),
                " seconds left"
              )
            )
          )
        )
      case None =>
        div(
          style := "position:relative;width:100%;height:100%;background:#efefef;",
          div(
            cls := "messenger-title",
            style := "height:34px;background:#bfefff;color:#111;font-weight:bold;padding:8px;",
            span(style := "color:#1a6cff;", "● "),
            "Sabotage Messenger 2000 - Send Disruption"
          ),
          div(style := "display:flex;height:calc(100% - 34px);",
            div(style := "width:23%;border:2px solid #777;border-top:0;background:#f6f6f6;",
              div(style := "font-weight:bold;padding:10px;", "Online Players"),
              progressRows
            ),
            div(style := "position:relative;width:77%;border:2px solid #777;border-left:0;border-top:0;",
              div(
                style := "margin:24px 28px;border:1px solid #777;padding:12px;background:white;",
                targetInfo
              ),
              div(
                style := "position:absolute;right:35px;bottom:38px;width:430px;border:2px solid #777;border-radius:9px;padding:12px;background:#bfefff;",
                div(style := "font-weight:bold;color:#02029e;margin-bottom:8px;", "Type this phrase to send sabotage text:"),
                div(style := "display:flex;gap:8px;",
                  textarea(
                    style := "width:100%;height:68px;resize:none;border:2px solid #777;background:white;padding:8px;font-family:monospace;font-size:16px;",
                    draft,
                    oninput := { (e: org.scalajs.dom.Event) =>
                      draft = e.target.asInstanceOf[HTMLTextAreaElement].value
                    }
                  ),
                  button(
                    style := "align-self:end;height:34px;width:48px;font-weight:bold;",
                    ">>",
                    onclick := { () =>
                      target.foreach { player =>
                        val messageId = (System.currentTimeMillis() % 100000).toInt
                        sendEvent(Event.InGame(InGameEvent.ChallengeAttempt(player, messageId, draft)))
                      }
                    }
                  )
                )
              )
            )
          )
        )

    div(
      style := "height:100vh;box-sizing:border-box;background:#287b8f;font-family:Arial,sans-serif;padding:8px;",
      div(
        style := "height:calc(100vh - 62px);border:4px solid #5bc6cf;box-shadow:inset 0 0 0 2px #111;",
        mainContent
      ),
      div(
        style := "height:48px;margin-top:6px;border:2px solid #777;background:#dcdcdc;display:flex;align-items:center;gap:8px;padding:4px;",
        div(style := "border:2px solid #777;padding:6px 10px;background:#eee;font-weight:bold;", "▦ Start"),
        div(style := "border:2px solid #777;padding:6px 10px;background:#eee;", "▰ editor"),
        div(style := "border:2px solid #777;padding:6px 10px;background:white;font-weight:bold;", "✉ Messages")
      )
    )

  override protected def render(userId: UserId, view: View): Frag = 
    frag(
      view match
        case PhaseView.InGame(playerData, globalData) =>
          messenger(playerData, globalData)
        case PhaseView.GameOver(winner, globalData) =>
          frag(
          frag(s"And the winner is: $winner ", globalData.toString()),
          button("Play again", onclick := {() => sendEvent(Event.GameOver(GameOverEvent.PlayAgain))}))
        case PhaseView.MainMenu(ready) =>
          frag(
            h3("Main menu"),
            ready.toList.map((user, uval) => div(
              p(s"${user}: $uval"),
              )),
            button("ready?", onclick := {() => sendEvent(Event.MainMenu(MainMenuEvent.ChangeReadyStatus(!ready(userId))))}),
            button("Start game", onclick := {() =>  if ready.forall((_, ready) => ready) then sendEvent(Event.MainMenu(MainMenuEvent.StartGame))})
          )
    )

  override val wire: AppWire[Event, View] = Wire
