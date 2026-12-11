package apps.ul2026app111

import cs214.webapp.*
import cs214.webapp.server.*
import scala.util.Try
import java.util.Date
import cs214.webapp.utils.WebappSuite

class Tests extends WebappSuite[Event, State, View]:

  private val testConfig = AppConfigLoader.config.copy(
    codeSnippetsNum = 1,
    challengeDurationMillis = 20
  )

  override val sm: Logic = new Logic(testConfig)

  private val players = USER_IDS

  // Start a game through the same lobby events used by real players.
  private def startGame(): State =
    var state = sm.init(players)

    players.foreach { player =>
      state = assertSingleRender(
        sm.transition(state)(
          player,
          Event.MainMenu(MainMenuEvent.ChangeReadyStatus(true))
        )
      )
    }

    assertSingleRender(
      sm.transition(state)(
        UID0,
        Event.MainMenu(MainMenuEvent.StartGame)
      )
    )

  // Submit the next lines of the actual snippet, using normal game events.
  private def submitLines(
      initialState: State,
      player: UserId,
      numberOfLines: Int
  ): State =
    var state = initialState

    for _ <- 0 until numberOfLines do
      val line = state match
        case Phase.InGame(_, globalData, _) =>
          val currentLine = state match
            case Phase.InGame(playerData, _, _) =>
              playerData(player).currentLine
            case _ => fail("Expected InGame")

          globalData.text(currentLine)
        case _ => fail("Expected InGame")

      state = assertSingleRender(
        sm.transition(state)(
          player,
          Event.InGame(InGameEvent.CodeLineSubmit(line))
        )
      )

    state

  private def gameText(state: State): List[String] =
    state match
      case Phase.InGame(_, globalData, _) => globalData.text
      case _ => fail("Expected InGame")

  private def sendChallenge(
      state: State,
      sender: UserId,
      target: UserId,
      messageId: Int
  ): State =
    val prompt = testConfig.templates.head.prompt

    assertSingleRender(
      sm.transition(state)(
        sender,
        Event.InGame(
          InGameEvent.ChallengeAttempt(target, messageId, prompt)
        )
      )
    )

  private def playerData(state: State): Map[UserId, PlayerData] =
    state match
      case Phase.InGame(data, _, _) => data
      case _ => fail("Expected InGame")

  private def globalData(state: State): GlobalData =
    state match
      case Phase.InGame(_, data, _) => data
      case _ => fail("Expected InGame")


  // ------------------------------------------------------------
  // Lobby and game initialization
  // ------------------------------------------------------------

  test("initial state has all players not ready"):
    sm.init(players) match
      case Phase.MainMenu(ready, config) =>
        assertEquals(ready, players.map(_ -> false).toMap)
        assertEquals(config, testConfig)
      case other =>
        fail(s"Expected MainMenu, got $other")

  test("players can become ready"):
    var state = sm.init(players)

    players.foreach { player =>
      state = assertSingleRender(
        sm.transition(state)(
          player,
          Event.MainMenu(MainMenuEvent.ChangeReadyStatus(true))
        )
      )
    }

    state match
      case Phase.MainMenu(ready, _) =>
        assert(ready.values.forall(_.self))
      case other =>
        fail(s"Expected MainMenu, got $other")

  test("starting a game initializes every player"):
    val state = startGame()

    state match
      case Phase.InGame(playerData, globalData, config) =>
        assertEquals(playerData.keySet, players.toSet)
        assertEquals(globalData.progress.keySet, players.toSet)
        assert(playerData.values.forall(_.currentLine == 0))
        assert(globalData.progress.values.forall(_ == 0))
        assertEquals(config, testConfig)
        assert(globalData.text.nonEmpty)
      case other =>
        fail(s"Expected InGame, got $other")


  // ------------------------------------------------------------
  // Typing
  // ------------------------------------------------------------

  test("submitting the correct line advances progress"):
    val initial = startGame()
    val line = gameText(initial).head

    val next = assertSingleRender(
      sm.transition(initial)(
        UID0,
        Event.InGame(InGameEvent.CodeLineSubmit(line))
      )
    )

    next match
      case Phase.InGame(data, global, _) =>
        assertEquals(data(UID0).currentLine, 1)
        assertEquals(global.progress(UID0), line.length)
      case other =>
        fail(s"Expected InGame, got $other")

  test("submitting an incorrect line changes nothing"):
    val initial = startGame()

    val result = sm.transition(initial)(
      UID0,
      Event.InGame(InGameEvent.CodeLineSubmit("incorrect line"))
    )

    assertEquals(result.get, Seq.empty)

  test("a player wins after submitting every line"):
    val initial = startGame()
    val lines = gameText(initial)

    assert(lines.nonEmpty)

    var state = initial

    lines.foreach { line =>
      state = assertSingleRender(
        sm.transition(state)(
          UID0,
          Event.InGame(InGameEvent.CodeLineSubmit(line))
        )
      )
    }

    state match
      case Phase.GameOver(winner, scores, _) =>
        assertEquals(winner, UID0)
        assertEquals(scores(UID0), lines.map(_.length).sum)
      case other =>
        fail(s"Expected GameOver, got $other")


  // ------------------------------------------------------------
  // Challenges
  // ------------------------------------------------------------

  test("challenge attempt registers a challenge for the target"):
    val initial = startGame()

    val next = sendChallenge(initial, UID0, UID1, 42)

    val received = playerData(next)(UID1).challenges

    assertEquals(received.size, 1)
    assertEquals(received.head.sender, UID0)
    assertEquals(received.head.target, UID1)
    assertEquals(received.head.messageId, 42)
    assertEquals(received.head.message, testConfig.templates.head.prompt)

  test("correct response removes the challenge without penalty"):
    val initial = submitLines(startGame(), UID1, 2)
    val challenged = sendChallenge(initial, UID0, UID1, 1)

    val beforeScore = globalData(challenged).progress(UID1)
    val beforeLine = playerData(challenged)(UID1).currentLine
    val correctResponse = testConfig.templates.head.correctResponseId

    val next = assertSingleRender(
      sm.transition(challenged)(
        UID1,
        Event.InGame(
          InGameEvent.ChallengeResponse(1, correctResponse)
        )
      )
    )

    assertEquals(playerData(next)(UID1).challenges, Nil)
    assertEquals(playerData(next)(UID1).currentLine, beforeLine)
    assertEquals(globalData(next).progress(UID1), beforeScore)

  test("incorrect response removes a line and its score"):
    val initial = submitLines(startGame(), UID1, 2)
    val challenged = sendChallenge(initial, UID0, UID1, 2)

    val lines = gameText(challenged)
    val beforeScore = globalData(challenged).progress(UID1)
    val correctResponse = testConfig.templates.head.correctResponseId

    val next = assertSingleRender(
      sm.transition(challenged)(
        UID1,
        Event.InGame(
          InGameEvent.ChallengeResponse(2, correctResponse + 1)
        )
      )
    )

    assertEquals(playerData(next)(UID1).challenges, Nil)
    assertEquals(playerData(next)(UID1).currentLine, 1)
    assertEquals(
      globalData(next).progress(UID1),
      beforeScore - lines(1).length
    )

  test("late response removes a line and its score"):
    val initial = submitLines(startGame(), UID1, 2)
    val challenged = sendChallenge(initial, UID0, UID1, 3)

    val lines = gameText(challenged)
    val beforeScore = globalData(challenged).progress(UID1)
    val correctResponse = testConfig.templates.head.correctResponseId

    // Wait beyond the configured challenge duration.
    Thread.sleep(50)

    val next = assertSingleRender(
      sm.transition(challenged)(
        UID1,
        Event.InGame(
          InGameEvent.ChallengeResponse(3, correctResponse)
        )
      )
    )

    assertEquals(playerData(next)(UID1).challenges, Nil)
    assertEquals(playerData(next)(UID1).currentLine, 1)
    assertEquals(
      globalData(next).progress(UID1),
      beforeScore - lines(1).length
    )

  test("a timeout before the deadline does not resolve a challenge"):
    val initial = startGame()
    val challenged = sendChallenge(initial, UID0, UID1, 4)

    val result = sm.transition(challenged)(
      UID1,
      Event.InGame(InGameEvent.ChallengeTimeout(4))
    )

    assertEquals(result.get, Seq.empty)

  test("players can have concurrent challenges and respond differently"):
    var state = startGame()

    state = submitLines(state, UID1, 2)
    state = submitLines(state, UID2, 2)

    state = sendChallenge(state, UID0, UID1, 10)
    state = sendChallenge(state, UID0, UID2, 11)

    val lines = gameText(state)
    val score1 = globalData(state).progress(UID1)
    val score2 = globalData(state).progress(UID2)
    val correctResponse = testConfig.templates.head.correctResponseId

    // UID1 answers correctly.
    state = assertSingleRender(
      sm.transition(state)(
        UID1,
        Event.InGame(
          InGameEvent.ChallengeResponse(10, correctResponse)
        )
      )
    )

    // UID2 answers incorrectly.
    state = assertSingleRender(
      sm.transition(state)(
        UID2,
        Event.InGame(
          InGameEvent.ChallengeResponse(11, correctResponse + 1)
        )
      )
    )

    assertEquals(playerData(state)(UID1).challenges, Nil)
    assertEquals(playerData(state)(UID1).currentLine, 2)
    assertEquals(globalData(state).progress(UID1), score1)

    assertEquals(playerData(state)(UID2).challenges, Nil)
    assertEquals(playerData(state)(UID2).currentLine, 1)
    assertEquals(
      globalData(state).progress(UID2),
      score2 - lines(1).length
    )


  // ------------------------------------------------------------
  // Game over
  // ------------------------------------------------------------

  test("playing again returns players to the lobby"):
    val initial = startGame()
    val lines = gameText(initial)

    var state = initial
    lines.foreach { line =>
      state = assertSingleRender(
        sm.transition(state)(
          UID0,
          Event.InGame(InGameEvent.CodeLineSubmit(line))
        )
      )
    }

    val lobby = assertSingleRender(
      sm.transition(state)(
        UID0,
        Event.GameOver(GameOverEvent.PlayAgain)
      )
    )

    lobby match
      case Phase.MainMenu(ready, _) =>
        assertEquals(ready.keySet, players.toSet)
        assert(ready.values.forall(!_))
      case other =>
        fail(s"Expected MainMenu, got $other")


  // ------------------------------------------------------------
  // Wire formats
  // ------------------------------------------------------------

  test("all event variants survive wire encoding and decoding"):
    val events = List(
      Event.MainMenu(MainMenuEvent.StartGame),
      Event.MainMenu(MainMenuEvent.ChangeReadyStatus(true)),
      Event.InGame(InGameEvent.CodeLineSubmit("some code")),
      Event.InGame(InGameEvent.ChallengeAttempt(UID1, 7, "prompt")),
      Event.InGame(InGameEvent.ChallengeResponse(7, 1)),
      Event.InGame(InGameEvent.ChallengeTimeout(7)),
      Event.GameOver(GameOverEvent.PlayAgain)
    )

    events.foreach { event =>
      assertEquals(event.testEventWire, event)
    }

  test("all view variants survive wire encoding and decoding"):
    val initial = sm.init(players)
    val menuView = sm.project(initial)(UID0).testViewWire

    val inGame = startGame()
    val challenged = sendChallenge(inGame, UID0, UID1, 99)
    val inGameView = sm.project(challenged)(UID1).testViewWire

    val lines = gameText(inGame)
    var finished = inGame

    lines.foreach { line =>
      finished = assertSingleRender(
        sm.transition(finished)(
          UID0,
          Event.InGame(InGameEvent.CodeLineSubmit(line))
        )
      )
    }

    val gameOverView = sm.project(finished)(UID0).testViewWire

    assertEquals(menuView, sm.project(initial)(UID0))
    assertEquals(inGameView, sm.project(challenged)(UID1))
    assertEquals(gameOverView, sm.project(finished)(UID0))
