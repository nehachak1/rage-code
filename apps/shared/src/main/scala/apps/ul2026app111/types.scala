package apps.ul2026app111

import cs214.webapp.UserId
import java.util.Date


/**
 * Events that can occur during an active game
 */
enum InGameEvent:

  /** Submits a line of code typed by the player. */
  case CodeLineSubmit(line: String)

  /** Sends a challenge to another player based on a submitted message. */
  case ChallengeAttempt(target: UserId, msgId: Int, msgLine: String)

  /** Submits a response to an existing challenge. */
  case ChallengeResponse(challengeId: Int, responseId: Int)

  /** Signals that a challenge has reached its deadline. 
   * 
   * If the challenge was already responded to, the server ignores this event*/
  case ChallengeTimeout(challengeId: Int)

/**
 * Events related to the main menu and player readiness.
 */
enum MainMenuEvent:
  /** Requests to start a new game. 
   * 
   * The game can start only once all players are ready
  */
  case StartGame

  /** Changes the readiness status of a player. */
  case ChangeReadyStatus(ready: Boolean)

/**
 * Events that can occur after a game has ended.
 */
enum GameOverEvent:
  /** Requests to start another game. 
   * 
   * Returns to the main menu 
  */
  case PlayAgain

/**
 * Represents any event that can be processed by the state machine.
 *
 * Events are grouped according to the game phase in which they occur.
 */
enum Event:
  case MainMenu(ev: MainMenuEvent)
  case InGame(ev: InGameEvent)
  case GameOver(ev: GameOverEvent)

/**
 * Represents a challenge sent from one player to another.
 *
 * A challenge contains a message, a list of possible responses,
 * the identifier of the correct response, and a deadline.
 *
 * @param sender the player who sent the challenge
 * @param target the player who must respond to the challenge
 * @param messageId the identifier of the message associated with the challenge
 * @param message the message presented to the target player
 * @param options the available response options
 * @param correctResponseId the identifier of the correct response
 * @param timeDue the deadline by which the challenge must be answered
 */
case class Challenge(
    sender: UserId,
    target: UserId,
    messageId: Int,
    message: String,
    options: List[String],
    correctResponseId: Int,
    timeDue: Date
)

/** Challenge data safe to send to the player receiving it.
  * The correct response ID is deliberately omitted so the client cannot
  * inspect the answer before responding.
  */
case class ChallengeView(
    sender: UserId,
    target: UserId,
    messageId: Int,
    message: String,
    options: List[String],
    timeDue: Date
)

/**
 * Defines a reusable template for generating challenges.
 *
 * Templates provide the prompt and possible responses, including
 * the identifier of the correct response.
 *
 * @param prompt the challenge prompt
 * @param options the available response options
 * @param correctResponseId the identifier of the correct response
 */
case class SabotageTemplate(
    prompt: String,
    options: List[String],
    correctResponseId: Int
)

/** Sabotage template data safe to send to clients.
  * The server-only correct response ID is deliberately omitted.
  */
case class SabotageTemplateView(prompt: String, options: List[String])

/**
 * Contains the application-wide configuration used by the game.
 *
 * Includes application metadata, game constraints, timing settings,
 * available code snippets, challenge templates, and display labels.
 *
 * @param appName the name of the application
 * @param appDescription a description of the application
 * @param year the year associated with the application
 * @param challengeDurationMillis the duration of a challenge in milliseconds
 * @param minimumPlayers the minimum number of players required to start a game
 * @param maximumPlayers the maximum number of players allowed in a game
 * @param codeSnippetsNum the number of available code snippets
 * @param clockUpdateIntervalMillis the interval between clock updates in milliseconds
 * @param countdownUpdateIntervalMillis the interval between countdown updates in milliseconds
 * @param templates the available challenge templates
 * @param labels a mapping of label identifiers to their display text
 */
case class AppConfig(
    appName: String,
    appDescription: String,
    year: Int,
    challengeDurationMillis: Int,
    minimumPlayers: Int,
    maximumPlayers: Int,
    codeSnippetsNum: Int,
    clockUpdateIntervalMillis: Int,
    countdownUpdateIntervalMillis: Int,
    templates: List[SabotageTemplate],
    labels: Map[String, String]
)

/** Public configuration sent to clients, with answer keys omitted. */
case class AppConfigView(
    appName: String,
    appDescription: String,
    year: Int,
    challengeDurationMillis: Int,
    minimumPlayers: Int,
    maximumPlayers: Int,
    codeSnippetsNum: Int,
    clockUpdateIntervalMillis: Int,
    countdownUpdateIntervalMillis: Int,
    templates: List[SabotageTemplateView],
    labels: Map[String, String]
)

/**
 * Stores the game data specific to an individual player.
 *
 * @param challenges the challenges associated with the player
 * @param currentLine the index of the player's current code line
 */
case class PlayerData(
    challenges: List[Challenge],
    currentLine: Int
)

/** Per-player data safe to include in that player's client view.
  * A player's view contains only their own challenges, line index and whether they have an outgoing challenge
  */
case class PlayerDataView(
    challenges: List[ChallengeView],
    currentLine: Int,
    hasPendingOutgoingChallenge: Boolean
)

/**
 * Stores data shared across all players during a game.
 *
 * @param progress the current progress of each player, indexed by user ID
 * @param text the lines of the code snippet being used in the game
 */
case class GlobalData(
    progress: Map[UserId, Int],
    text: List[String]
)

/** Defines the information made available to clients for each game phase.
  * In-game views combine the recipient's private player data with shared
  * progress and snippet data; private answer keys remain server-side.
  */
enum PhaseView:
  case MainMenu(ready: Map[UserId, Boolean], config: AppConfigView)
  case InGame(playerData: PlayerDataView, globalData: GlobalData, config: AppConfigView)
  case GameOver(winner: UserId, scores: Map[UserId, Int], config: AppConfigView)

/**
 * Represents the complete internal state of the game state machine.
 *
 * The state is defined by the current game phase and contains all data
 * required by the backend to process events and determine state transitions.
 */
enum Phase:
  case MainMenu(ready: Map[UserId, Boolean], config: AppConfig)
  case InGame(playerData: Map[UserId, PlayerData], globalData: GlobalData, config: AppConfig)
  case GameOver(winner: UserId, scores: Map[UserId, Int], config: AppConfig)

/**
 * Alias for the internal state of the game state machine.
 */
type State = Phase

/**
 * Alias for the data representation sent to clients.
 */
type View = PhaseView
