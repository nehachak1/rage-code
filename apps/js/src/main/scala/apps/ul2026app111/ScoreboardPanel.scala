package apps.ul2026app111

import cs214.webapp.UserId
import scalatags.JsDom.all.*

object ScoreboardPanel:

  def progressPercent(progress: Int, text: List[String]): Int =
    val totalCharacters = math.max(1, text.map(_.length).sum)
    (progress * 100 / totalCharacters).max(0).min(100)

  def render(
      userId: UserId,
      progress: Map[UserId, Int],
      text: List[String],
      config: AppConfigView,
      footer: Frag = frag()
  ): Frag =
    val rankedPlayers = progress.keys.toSeq.sortBy(player => -progress(player))
    val leader = rankedPlayers.headOption.filter(player => progress(player) > 0)
    div(
      cls := "progress-panel",
      div(cls := "progress-heading", config.labels.getOrElse("progressHeading", "Progress")),
      div(
        cls := "scoreboard",
        rankedPlayers.map { player =>
          val percent = progressPercent(progress(player), text)
          val labelText =
            if player == userId then
              if leader.contains(player) then config.labels("youLead") else config.labels("you")
            else if leader.contains(player) then s"$player (${config.labels("leadSuffix")})"
            else player
          div(
            cls := "score-player",
            div(
              cls := "score-label-row",
              span(labelText),
              span(s"$percent${config.labels("percentSuffix")}")
            ),
            div(cls := "score-track", div(cls := "score-fill", style := s"--progress-width: $percent%"))
          )
        }
      ),
      footer
    )
