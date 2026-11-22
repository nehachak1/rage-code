package apps.ul2026app111

import scala.scalajs.js.annotation.JSExportTopLevel
import cs214.webapp.*
import cs214.webapp.client.*
import cs214.webapp.client.graphics.WebClientAppInstance
import scalatags.JsDom.all.*

@JSExportTopLevel("ul2026app111")
object UI extends WSClientApp:

  def appId: String = "ul2026app111"
  def uiId: String = "html"

  def init(userId: UserId, sendMessage: ujson.Value => Unit, target: Target): ClientAppInstance =
    Instance(userId, sendMessage, target)

class Instance(userId: UserId, sendMessage: ujson.Value => Unit, target: Target)
  extends WebClientAppInstance[Event, View](userId, sendMessage, target):


  override protected def render(userId: UserId, view: View): Frag = 
    frag(h2("Rage Code"))

  override val wire: AppWire[Event, View] = Wire
