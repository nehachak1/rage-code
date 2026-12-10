package apps.ul2026app111

import java.util.Properties
import scala.util.Random
import scala.io.Source
import scala.util.Using

/**
 * Selects code snippets from a collection of text files.
 *
 * The files are named sequentially (`text0.txt`, `text1.txt`, etc.),
 * and are located in `/www/static/ul2026app111/`.
 *
 * @param textsNum the total number of available text files. Files are
 *                 indexed from 0 to `textsNum - 1`.
 *
 * Each call to `nextSnippet` selects and returns the contents of one file
 * as a list of lines. The selection is random, but the same file is never
 * selected in two consecutive calls (unless only one file is available).
 */
case class CodeSnippetSelector(val textsNum: Int):
  require(textsNum > 0)
  var lastText = -1 //initial value is -1 to indicate any text can be chosen

  def nextSnippet =
    val selectedText = if textsNum == 1 then 0
    else if lastText == -1 then Random.nextInt(textsNum)
    else (lastText + 1 + Random.nextInt(textsNum - 1)) % textsNum

    lastText = selectedText

    assert(selectedText >= 0 && selectedText < textsNum)

    val textStream = Option(
      this.getClass.getResourceAsStream(
        s"/www/static/ul2026app111/text${selectedText}.txt"
      )
    ).getOrElse(throw RuntimeException("Code snippet text file not found"))

    Using.resource(Source.fromInputStream(textStream)) { source =>
      source.getLines().toList
    }
