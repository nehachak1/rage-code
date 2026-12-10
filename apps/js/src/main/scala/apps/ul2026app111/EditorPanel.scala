package apps.ul2026app111

import org.scalajs.dom
import org.scalajs.dom.{HTMLElement, KeyboardEvent}
import scalatags.JsDom.all.* 
import cs214.webapp.UserId


class EditorPanel(userId: UserId, sendEvent: Event => Unit):

    private var typedLine: String = ""
    private var whichLine: Int = 0
    private var alreadySubmitted: Boolean = false

    def syncWithServer(serverline: Int): Unit = 
        require( serverline >= 0, "Server line index must be non-negative")
        if serverline != whichLine then 
            whichLine = serverline
            typedLine = ""
            alreadySubmitted = false

    def splitTypedLine(typed: String, target: String): (String, String, String) = {
        val matchingCount = typed.zip(target).takeWhile((a,b)=> a == b).length
        val correctPart= typed.take(matchingCount)
        val wrongPart = typed.drop(matchingCount)
        val ghostPart = target.drop(typed.length)
        (correctPart, wrongPart, ghostPart)
    }.ensuring{case (correct, wrong, ghost)=>
        correct.length + wrong.length == typed.length
        correct.length + ghost.length <= target.length
    }
    
    def clearCurrentInput(): Unit = 
        typedLine= ""
        alreadySubmitted = false
    
    def reset(): Unit =
        typedLine = ""
        whichLine = 0
        alreadySubmitted = false
    
    private def renderCodelines(globalData: GlobalData, playerData: PlayerDataView): Frag =
         val currentIdx = playerData.currentLine

         div(
            id:= "code-editor-lines",
            cls:= "code-editor-lines",
            globalData.text.zipWithIndex.map{ case (targetLine, idx) =>
                if idx < currentIdx then 
                    div(cls:= "code-line is-completed", if targetLine.isEmpty then "\u00A0" else targetLine)
                else if idx == currentIdx then
                    val (correctPart, wrongPart, ghostPart) = splitTypedLine(typedLine, targetLine)
                    div (
                        cls:= "code-line is-active",
                        span(cls:= "char-correct", correctPart),
                        if wrongPart.nonEmpty then span(cls:= "char-wrong", wrongPart) else frag(),
                        span (cls := "editor-caret", "|"),
                        span(cls:= "char-ghost", ghostPart)
                    )
                else 
                    div(cls:= "code-line char-ghost", if targetLine.isEmpty then "\u00A0" else targetLine)           
                }

         )

    private def refreshCodeLines (globalData: GlobalData, playerData: PlayerDataView): Unit =
        Option(dom.document.getElementById("code-editor-lines")).foreach{ container =>
            container.innerHTML = ""
            container.replaceWith(renderCodelines(globalData, playerData).render)
        }

    private def trySubmitLine(targetLine: String): Unit = 
        if typedLine == targetLine && !alreadySubmitted then 
            alreadySubmitted = true
            sendEvent(Event.InGame(InGameEvent.CodeLineSubmit(typedLine)))

    private def handleKeyDown(e: KeyboardEvent, globalData: GlobalData, playerData: PlayerDataView): Unit =
        val lineIdx = playerData.currentLine
        if lineIdx >= globalData.text.length then return
        val targetLine = globalData.text(lineIdx)

        if e.ctrlKey || e.metaKey || e.altKey then return
        
        e.key match
            case "Backspace" =>
                e.preventDefault()
                if typedLine.nonEmpty then
                    typedLine = typedLine.dropRight(1)
                    refreshCodeLines(globalData, playerData)
            
            case "Tab" => 
                e.preventDefault()
                val leadingSpaces= targetLine.takeWhile(_ ==' ')
                if typedLine.length < leadingSpaces.length() && leadingSpaces.startsWith(typedLine) then
                    typedLine = leadingSpaces
                refreshCodeLines(globalData, playerData)
                trySubmitLine(targetLine)
            
            case "Enter" => 
                e.preventDefault()
                trySubmitLine(targetLine)

            case key if key.length==1 => 
                e.preventDefault()
                typedLine += key
                refreshCodeLines(globalData, playerData)
                trySubmitLine(targetLine)

            case _=> ()
    
    def render(
        playerData: PlayerDataView,
        globalData: GlobalData,
        config: AppConfigView,
        scoreBars: Frag,
        clockText: String,
        onOpenMessenger: () => Unit,
        startMenuVisible: Boolean,
        onToggleStartMenu: () => Unit,
        onOpenMessagesFromStartMenu: () => Unit
    ): Frag = 
        syncWithServer(playerData.currentLine)

        val incoming = playerData.challenges.headOption
        val messageCount = playerData.challenges.length
        val messagesLabel = 
            if messageCount > 0 then
                config.labels("messagesWithCount").replace("{count}", messageCount.toString)
            else 
                config.labels("messagesButton")

        val remainingSeconds = incoming.map{ c => 
            math.max(0, math.ceil((c.timeDue.getTime-System.currentTimeMillis()).toDouble/1000).toInt)
            }
        val trayContent = remainingSeconds match
            case Some(secs) =>
                div(
                    cls:= "taskbar-warning-tray",
                    span(s"${config.labels("incomingTitleIcon")} "),
                    span(id:= "challenge-countdown", secs.toString)
                )
            case None => div(id := "desktop-clock", cls:= "desktop-clock", clockText)

        div(
            cls:= "desktop-shell",
            div(
                cls:= "split-workspace",
                div(
                    id:= "code-editor-window",
                    cls:= "editor-window",
                    tabindex:= 0,
                    onkeydown:= { (e: KeyboardEvent) => handleKeyDown(e, globalData, playerData)},
                    div(
                        cls:= "editor-titlebar",
                        div(cls:= "window-title", "CodeEditor.exe - [snippet.code]"),
                        div(
                            cls:= "window-controls",
                            button(cls:= "window-control", config.labels("minimizeButton")),
                            button(cls:= "window-control", config.labels("maximizeButton")),
                            button(cls:="window-control", config.labels("closeButton"))
                        ) 
                    ),
                    div(
                        cls:= "editor-menubar",
                        span("File"), span("Edit"), span ("View"), span("Help")
                    ),
                    div(
                        cls:= "editor-body",
                        onclick:={()=> focusEditor()},
                        renderCodelines(globalData, playerData)
                    )
                ),
                div(
                    cls:= "editor-sidebar",
                    div(cls:= "sidebar-scoreboard", scoreBars),
                    incoming match
                        case Some(challenge) => 
                            button(
                                cls:= "incoming-alert-card",
                                `type` := "button",
                                onclick:= {()=> onOpenMessenger()},
                                div(cls := "incoming-alert-title", "You got a text!"),
                                div(
                                    cls:= "incoming-alert-body",
                                    b(challenge.sender),
                                    " — Click here to reply before time runs out!"
                                )
                            )
                        case None =>frag()
                )
            ), 
            div(
                cls:= "taskbar",
                button(
                    cls:= "taskbar-button",
                    config.labels("startButton"),
                    onclick:= {()=> onToggleStartMenu()}
                ),
                button(
                    cls:= "editor-tab is-active",
                    config.labels("editorButton"),
                    onclick:= {() => focusEditor()}
                ),
                button(
                    cls := (if messageCount > 0 then "messages-tab has-alert" else "messages-tab"),
                    messagesLabel,
                    onclick:= {()=> onOpenMessenger()}
                ),
                trayContent,
                div(
                    id := "start-menu",
                    cls := (if startMenuVisible then "start-menu is-open" else "start-menu"),
                    button(
                        cls := "start-menu-button",
                        config.labels("openMessages"),
                        onclick := {()=> onOpenMessagesFromStartMenu()}
                    )
                )
            )

        )
    
    def focusEditor(): Unit=
            Option(dom.document.getElementById("code-editor-window"))
                .foreach(_.asInstanceOf[HTMLElement].focus())

        
