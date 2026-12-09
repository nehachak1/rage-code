package apps.ul2026app111

import java.util.Properties
import scala.util.Random
import scala.io.Source
import scala.util.Using

object CodeSnippetSelector:
  var lastText = -1

  def nextSnippet =
    val textsNum = AppConfigLoader.config.codeSnippetsNum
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
