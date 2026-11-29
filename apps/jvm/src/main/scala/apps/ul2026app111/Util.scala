package apps.ul2026app111

import cs214.webapp.UserId
import java.util.Properties
import scala.util.Random
import scala.io.Source
import scala.util.Using

val DEBUG_TEXT = List(
  "a",
  "b",
  "c"
)

def newInGameState(
    players: Seq[UserId],
    DEBUG_USE_MOCK_TEXT: Boolean = false
): State =
  Phase.InGame(
    players.map((_, PlayerData(List(), 0))).toMap,
    GlobalData(
      players.map((_, 0)).toMap,
      if DEBUG_USE_MOCK_TEXT then DEBUG_TEXT else CodeSnippetSelector.nextSnippet
    )
  )
def mainMenuState(players: Seq[UserId]): State =
  Phase.MainMenu(players.map((_, false)).toMap)

object CodeSnippetSelector:
  val textsNum =
    val properties = new Properties()

    val propertiesStream = Option(
      this.getClass.getResourceAsStream(
        "/www/static/ul2026app111/config.properties"
      )
    ).getOrElse(throw RuntimeException("Properties file not found"))

    try
      properties.load(propertiesStream)
    finally
      propertiesStream.close
    properties.getProperty("texts_num").toInt

  var lastText = -1

  def nextSnippet =
    val selectedText = if textsNum == 1 then 0
    else if lastText == -1 then Random.nextInt(textsNum)
    else (lastText + 1 + Random.nextInt(textsNum - 1)) % textsNum

    lastText = selectedText

    val textStream = Option(
      this.getClass.getResourceAsStream(
        s"/www/static/ul2026app111/text${selectedText}.txt"
      )
    ).getOrElse(throw RuntimeException("Code snippet text file not found"))

    Using.resource(Source.fromInputStream(textStream)) { source =>
      source.getLines().toList
    }
