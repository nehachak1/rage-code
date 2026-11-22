package apps.ul2026app111

import cs214.webapp.server.{StateMachine}
import cs214.webapp.*
import scala.util.Try
import scala.util.Success

class Logic extends StateMachine[Event, State, View] {

  override def appInfo: AppInfo = AppInfo(
    id = "ul2026app111",
    name = "Rage code",
    description = "Test your typing speed with your friends and infuriate them by interrupting their progress. Make sure to always reply in time!",
    year = 2026
  )

  override def wire: AppWire[Event, View] = Wire 

  override def init(clients: Seq[UserId]): State = ()

  override def transition(state: State)(userId: UserId, event: Event): Try[Seq[Action[State]]] = Success(Seq())

  override def project(state: State)(userId: UserId): View = ()

}

