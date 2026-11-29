package apps.ul2026app111

import scala.scalajs.js.annotation.JSExportTopLevel
import cs214.webapp.*
import cs214.webapp.client.*
import cs214.webapp.client.graphics.WebClientAppInstance
import scalatags.JsDom.all.*
import org.scalajs.dom.HTMLInputElement
import org.scalajs.dom.KeyboardEvent
@JSExportTopLevel("ul2026app111")
object UI extends WSClientApp:

  def appId: String = "ul2026app111"
  def uiId: String = "html"

  def init(userId: UserId, sendMessage: ujson.Value => Unit, target: Target): ClientAppInstance =
    Instance(userId, sendMessage, target)

class Instance(userId: UserId, sendMessage: ujson.Value => Unit, target: Target)
  extends WebClientAppInstance[Event, View](userId, sendMessage, target):


  override protected def render(userId: UserId, view: View): Frag = 
    frag(h2("Rage Code"), frag(
      view match
        case PhaseView.InGame(playerData, globalData) => frag(globalData.text.map(
          p(_)
        ),
        input(`type` := "text",
          onkeydown := { (e: KeyboardEvent) =>
            if (e.key == "Enter") 
              val value = e.target.asInstanceOf[HTMLInputElement].value
              sendEvent(Event.InGame(InGameEvent.CodeLineSubmit(value)))
            }),
        globalData.toString()
        )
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
    ))

  override val wire: AppWire[Event, View] = Wire
