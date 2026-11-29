package apps.ul2026app111

import java.util.Properties
import scala.util.Random
import scala.io.Source
import scala.util.Using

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
