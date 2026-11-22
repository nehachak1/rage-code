package apps.ul2026app111

import cs214.webapp.*
import ujson.Value
import scala.util.Try
import scala.util.Success
object Wire extends AppWire[Event, View] {

  override object eventFormat extends WireFormat[Event] {

    override def decode(json: Value): Try[Event] =
      Try {
        json("eventType").str match
          case "CodeLineSubmit" =>
            Event.InGame(InGameEvent.CodeLineSubmit(json("line").str))
          case _ => ???
      }

    override def encode(t: Event): Value =
      t match
        case Event.MainMenu(ev) =>
          ???
        case Event.InGame(ev) =>
          ev match
            case InGameEvent.CodeLineSubmit(line) =>
              ujson.Obj("eventType" -> "CodeLineSubmit", "line" -> line)
            case InGameEvent.ChallengeAttempt(target, msgId, msgLine)   => ???
            case InGameEvent.ChallengeResponse(challengeId, responseId) => ???

        case Event.GameOver(ev) =>
          ???

  }

  override object viewFormat extends WireFormat[View] {

    override def decode(json: Value): Try[View] =
      Try {
        json("phase").str match
          case "InGame" => PhaseView.InGame(
            playerData = PlayerData(json("challenges").arr.toList.map(challengeFormat.decode(_).get), json("currentLine").num.toInt),
            globalData = GlobalData(progress =  json("progress").obj.map((k,v ) => (k, v.num.toInt)).toMap, text = json("text").arr.map(_.str).toList)
            )
          case "GameOver" => PhaseView.GameOver(
            json("winner").str,
            json("scores").obj.map((k, v) => (k, v.num.toInt)).toMap
          ) 
      }

    override def encode(t: View): Value =
      t match
        case PhaseView.InGame(playerData, globalData) =>
          ujson.Obj(
            "phase" -> "InGame",
            "challenges" -> playerData.challenges.map(challengeFormat.encode(_)),
            "currentLine" -> playerData.currentLine,
            "progress" -> globalData.progress,
            "text" -> globalData.text,
            )
        case PhaseView.GameOver(winner, scores) =>
          ujson.Obj(
            "phase" -> "GameOver",
            "winner" -> winner,
            "scores" -> scores
          )
        case _ => ???
  }

  object challengeFormat extends WireFormat[Challenge] {
    override def encode(t: Challenge): Value = ???
    override def decode(json: Value): Try[Challenge] = ???
  }
}
