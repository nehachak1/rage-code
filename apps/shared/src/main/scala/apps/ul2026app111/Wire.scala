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
          case "StartGame"         => Event.MainMenu(MainMenuEvent.StartGame)
          case "ChangeReadyStatus" =>
            Event.MainMenu(MainMenuEvent.ChangeReadyStatus(json("ready").bool))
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
          case "ChallengeTimeout" =>
            Event.InGame(InGameEvent.ChallengeTimeout(json("challengeId").num.toInt))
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
            case InGameEvent.ChallengeTimeout(challengeId) =>
              ujson.Obj("eventType" -> "ChallengeTimeout", "challengeId" -> challengeId)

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
            ready = json("ready").obj.map((k,v) => (k, v.bool)).toMap,
            config = appConfigViewFormat.decode(json("config")).get
          )
          case "InGame" => PhaseView.InGame(
            playerData = PlayerDataView(
              challenges = json("challenges").arr.toList.map(challengeViewFormat.decode(_).get),
              currentLine = json("currentLine").num.toInt,
              hasPendingOutgoingChallenge = json("hasPendingOutgoingChallenge").bool
            ),
            globalData = GlobalData(progress =  json("progress").obj.map((k,v ) => (k, v.num.toInt)).toMap, text = json("text").arr.map(_.str).toList),
            config = appConfigViewFormat.decode(json("config")).get
            )
          case "GameOver" => PhaseView.GameOver(
            json("winner").str,
            json("scores").obj.map((k, v) => (k, v.num.toInt)).toMap,
            appConfigViewFormat.decode(json("config")).get
          ) 
      }

    override def encode(t: View): Value =
      t match
        case PhaseView.InGame(playerData, globalData, config) =>
          ujson.Obj(
            "phase" -> "InGame",
            "challenges" -> playerData.challenges.map(
              challengeViewFormat.encode(_)
            ),
            "currentLine" -> playerData.currentLine,
            "hasPendingOutgoingChallenge" -> playerData.hasPendingOutgoingChallenge,
            "progress" -> globalData.progress,
            "text" -> globalData.text,
            "config" -> appConfigViewFormat.encode(config)
            )
        case PhaseView.GameOver(winner, scores, config) =>
          ujson.Obj(
            "phase" -> "GameOver",
            "winner" -> winner,
            "scores" -> scores,
            "config" -> appConfigViewFormat.encode(config)
          )
        case PhaseView.MainMenu(ready, config) =>
          ujson.Obj(
            "phase" -> "MainMenu",
            "ready" -> ready,
            "config" -> appConfigViewFormat.encode(config)
          )
  }

  object appConfigViewFormat extends WireFormat[AppConfigView] {
    override def decode(json: Value): Try[AppConfigView] =
      Try {
        AppConfigView(
          appName = json("appName").str,
          appDescription = json("appDescription").str,
          year = json("year").num.toInt,
          challengeDurationMillis = json("challengeDurationMillis").num.toInt,
          minimumPlayers = json("minimumPlayers").num.toInt,
          maximumPlayers = json("maximumPlayers").num.toInt,
          codeSnippetsNum = json("codeSnippetsNum").num.toInt,
          clockUpdateIntervalMillis = json("clockUpdateIntervalMillis").num.toInt,
          countdownUpdateIntervalMillis = json("countdownUpdateIntervalMillis").num.toInt,
          templates = json("templates").arr.toList.map { template =>
            SabotageTemplateView(
              prompt = template("prompt").str,
              options = template("options").arr.map(_.str).toList
            )
          },
          labels = json("labels").obj.map((key, value) => (key, value.str)).toMap
        )
      }

    override def encode(config: AppConfigView): Value =
      ujson.Obj(
        "appName" -> config.appName,
        "appDescription" -> config.appDescription,
        "year" -> config.year,
        "challengeDurationMillis" -> config.challengeDurationMillis,
        "minimumPlayers" -> config.minimumPlayers,
        "maximumPlayers" -> config.maximumPlayers,
        "codeSnippetsNum" -> config.codeSnippetsNum,
        "clockUpdateIntervalMillis" -> config.clockUpdateIntervalMillis,
        "countdownUpdateIntervalMillis" -> config.countdownUpdateIntervalMillis,
        "templates" -> config.templates.map { template =>
          ujson.Obj(
            "prompt" -> template.prompt,
            "options" -> template.options
          )
        },
        "labels" -> config.labels
      )
  }

  object challengeViewFormat extends WireFormat[ChallengeView] {
    override def encode(t: ChallengeView): Value =
      ujson.Obj(
        "sender" -> t.sender,
        "target" -> t.target,
        "messageId" -> t.messageId,
        "message" -> t.message,
        "options" -> t.options,
        "timeDue" -> t.timeDue.getTime.toDouble
      )
    override def decode(json: Value): Try[ChallengeView] =
      Try {
        ChallengeView(
          sender = json("sender").str,
          target = json("target").str,
          messageId = json("messageId").num.toInt,
          message = json("message").str,
          options = json("options").arr.map(_.str).toList,
          timeDue = new Date(json("timeDue").num.toLong)
        )
      }
  }
}
