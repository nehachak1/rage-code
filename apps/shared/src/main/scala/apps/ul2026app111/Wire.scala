package apps.ul2026app111

import cs214.webapp.*
import ujson.Value
import scala.util.Try
import scala.util.Success
import java.util.Date
object Wire extends AppWire[Event, View] {

  override object eventFormat extends WireFormat[Event] {

    override def decode(json: Value): Try[Event] =
      Try {
        json("eventType").str match
          case "CodeLineSubmit" =>
            Event.InGame(InGameEvent.CodeLineSubmit(json("line").str))
          case "StartGame" => Event.MainMenu(MainMenuEvent.StartGame)
          case "ChangeReadyStatus" => Event.MainMenu(MainMenuEvent.ChangeReadyStatus(json("ready").bool))
          case "PlayAgain" => Event.GameOver(GameOverEvent.PlayAgain)
          case "ChallengeAttempt" =>
            Event.InGame(InGameEvent.ChallengeAttempt(
              json("target").str,
              json("messageId").num.toInt,
              json("message").str
            ))
          case "ChallengeResponse" =>
            Event.InGame(InGameEvent.ChallengeResponse(
              json("challengeId").num.toInt,
              json("responseId").num.toInt
            ))
          case _ => ???
      }

    override def encode(t: Event): Value =
      t match
        case Event.MainMenu(ev) =>
          ev match
            case MainMenuEvent.StartGame => 
              ujson.Obj("eventType" -> "StartGame")
            case MainMenuEvent.ChangeReadyStatus(ready) =>
              ujson.Obj("eventType" -> "ChangeReadyStatus", "ready" -> ready)
          
        case Event.InGame(ev) =>
          ev match
            case InGameEvent.CodeLineSubmit(line) =>
              ujson.Obj("eventType" -> "CodeLineSubmit", "line" -> line)
            case InGameEvent.ChallengeAttempt(target, msgId, msgLine) =>
              ujson.Obj(
                "eventType" -> "ChallengeAttempt",
                "target" -> target,
                "messageId" -> msgId,
                "message" -> msgLine
              )
            case InGameEvent.ChallengeResponse(challengeId, responseId) =>
              ujson.Obj(
                "eventType" -> "ChallengeResponse",
                "challengeId" -> challengeId,
                "responseId" -> responseId
              )

        case Event.GameOver(ev) =>
          ev match
            case GameOverEvent.PlayAgain => 
              ujson.Obj("eventType" -> "PlayAgain")

  }

  override object viewFormat extends WireFormat[View] {

    override def decode(json: Value): Try[View] =
      Try {
        json("phase").str match
          case "MainMenu" => PhaseView.MainMenu(
            ready = json("ready").obj.map((k,v) => (k, v.bool)).toMap
          )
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
        case PhaseView.MainMenu(ready) =>
          ujson.Obj(
            "phase" -> "MainMenu",
            "ready" -> ready
          )
  }

  object challengeFormat extends WireFormat[Challenge] {
    override def encode(t: Challenge): Value =
      ujson.Obj(
        "sender" -> t.sender,
        "target" -> t.target,
        "messageId" -> t.messageId,
        "message" -> t.message,
        "options" -> t.options,
        "correctResponseId" -> t.correctResponseId,
        "timeDue" -> t.timeDue.getTime
      )
    override def decode(json: Value): Try[Challenge] =
      Try {
        Challenge(
          sender = json("sender").str,
          target = json("target").str,
          messageId = json("messageId").num.toInt,
          message = json("message").str,
          options = json("options").arr.map(_.str).toList,
          correctResponseId = json("correctResponseId").num.toInt,
          timeDue = new Date(json("timeDue").num.toLong)
        )
      }
  }
}
