# ul2026app111

## Proposal

### General idea

The basic idea is a real-time multiplayer typing game where players (2-4) race to transcribe code excerpts while actively slowing down their opponent’s progress through disruptive messaging. This interaction is manifested through a side-panel chat feed where incoming messages trigger a strict countdown timer, forcing the targeted player to choose a reply within seconds, otherwise their typed code gets deleted. 

The core gameplay loop revolves around rapidly typing syntax-heavy code snippets while juggling urgent side-chat responses to protect progress. We will use standard programming language excerpts as the base text, paired with custom disruption mechanics that wipe out opponents who fail to reply in time. 

Throughout the match, a live progress tracker monitors their standing and strategically identifies who is in the lead. To balance different typing speeds and introduce player interaction, competitors can target an opponent and send them disruptive messages.


### User stories

1) As a player, when in a match, I want to type my code as fast and as correct as possible.
1) As a player who types slowly, I try to sabotage my enemies, preferably the ones with the most progress, by sending them messages that can delete part of their code.
1) As a player who gets sabotaged I want to reply to the message before the time runs out to keep my code and continue to type as fast as possible.
1) As a player I want to see what the progress is of other players so I can choose who to sabotage.


### Requirements

- There should be a partially transparent version of the code displayed in a textfield where users write their code.
- Each unit of code is sent to the server for evaluation if it’s correct, the player progress is updated.
- When one player finishes their code and the server verifies it, the game finishes with this player winning.
- There should be a progress bar visible to all players with their corresponding progress.
- When a player wants to sabotage another player, they click on a ‘messaging app’ icon which then opens.
- In a ‘messaging app’ player selects a player who he wants to target and types a predefined randomly selected message which then sends this message to the targeted player.
- When a player receives a message, a notification with the message content is shown as well as the timeframe of how fast the player has to respond.
- When a player clicks on a received message, it opens the ‘messaging app’ where the player has to select a correct response to the message (i.e. Question: When are you going for lunch today? Answer: Are you crazy? I have so much work I might as well eat my keyboard). The selection is made via clicking the appropriate response from a list of options.
- If a player correctly responds, they can continue where they left, if they didn't respond in time or correctly, they lose the most recent part of their code.


### Roles

1) **Jiri:** implementation of the backend - server-side game loop, web sockets, code validation, progress broadcasting, and reply timers.
1) **Anja:** frontend core: split-screen UI, code editor with the transparent text, key-stroke validation and live progress bars.
1) **Neha:** messaging and content: sabotage chat app, notifications popup, multiple-choice reply system and code snippet library (like choosing which code snippet we want to show).

## App configuration

The app’s prompts, reply choices, challenge duration, lobby player limits, UI labels, and app description are configured in `apps/jvm/src/main/resources/www/static/ul2026app111/app-config.json`. The retro lobby and messenger layouts and visual styling live in `messenger.css` beside that file. Code snippets and their count remain in `textN.txt` and `config.properties`.


### Mock-ups

![](mockups/app1.png)
![](mockups/app2.png)
![](mockups/app3.png)

## Getting started

To make it easy for you to get started with GitLab, here's a list of recommended next steps.

Already a pro? Just edit this README.md and make it your own. Want to make it easy? [Use the template at the bottom](#editing-this-readme)!

## Add your files

* [Create](https://docs.gitlab.com/user/project/repository/web_editor/#create-a-file) or [upload](https://docs.gitlab.com/user/project/repository/web_editor/#upload-a-file) files
* [Add files using the command line](https://docs.gitlab.com/topics/git/add_files/#add-files-to-a-git-repository) or push an existing Git repository with the following command:

```
cd existing_repo
git remote add origin https://gitlab.epfl.ch/cs214/ul/cs-214-2026-unguided-lab/ul2026app111.git
git branch -M main
git push -uf origin main
```

## Integrate with your tools

* [Set up project integrations](https://gitlab.epfl.ch/cs214/ul/cs-214-2026-unguided-lab/ul2026app111/-/settings/integrations)

## Collaborate with your team

* [Invite team members and collaborators](https://docs.gitlab.com/user/project/members/)
* [Create a new merge request](https://docs.gitlab.com/user/project/merge_requests/creating_merge_requests/)
* [Automatically close issues from merge requests](https://docs.gitlab.com/user/project/issues/managing_issues/#closing-issues-automatically)
* [Enable merge request approvals](https://docs.gitlab.com/user/project/merge_requests/approvals/)
* [Set auto-merge](https://docs.gitlab.com/user/project/merge_requests/auto_merge/)

## Test and Deploy

Use the built-in continuous integration in GitLab.

* [Get started with GitLab CI/CD](https://docs.gitlab.com/ci/quick_start/)
* [Analyze your code for known vulnerabilities with Static Application Security Testing (SAST)](https://docs.gitlab.com/user/application_security/sast/)
* [Deploy to Kubernetes, Amazon EC2, or Amazon ECS using Auto Deploy](https://docs.gitlab.com/topics/autodevops/requirements/)
* [Use pull-based deployments for improved Kubernetes management](https://docs.gitlab.com/user/clusters/agent/)
* [Set up protected environments](https://docs.gitlab.com/ci/environments/protected_environments/)

***

# Editing this README

When you're ready to make this README your own, just edit this file and use the handy template below (or feel free to structure it however you want - this is just a starting point!). Thanks to [makeareadme.com](https://www.makeareadme.com/) for this template.

## Suggestions for a good README

Every project is different, so consider which of these sections apply to yours. The sections used in the template are suggestions for most open source projects. Also keep in mind that while a README can be too long and detailed, too long is better than too short. If you think your README is too long, consider utilizing another form of documentation rather than cutting out information.

## Name
Choose a self-explaining name for your project.

## Description
Let people know what your project can do specifically. Provide context and add a link to any reference visitors might be unfamiliar with. A list of Features or a Background subsection can also be added here. If there are alternatives to your project, this is a good place to list differentiating factors.

## Badges
On some READMEs, you may see small images that convey metadata, such as whether or not all the tests are passing for the project. You can use Shields to add some to your README. Many services also have instructions for adding a badge.

## Visuals
Depending on what you are making, it can be a good idea to include screenshots or even a video (you'll frequently see GIFs rather than actual videos). Tools like ttygif can help, but check out Asciinema for a more sophisticated method.

## Installation
Within a particular ecosystem, there may be a common way of installing things, such as using Yarn, NuGet, or Homebrew. However, consider the possibility that whoever is reading your README is a novice and would like more guidance. Listing specific steps helps remove ambiguity and gets people to using your project as quickly as possible. If it only runs in a specific context like a particular programming language version or operating system or has dependencies that have to be installed manually, also add a Requirements subsection.

## Usage
Use examples liberally, and show the expected output if you can. It's helpful to have inline the smallest example of usage that you can demonstrate, while providing links to more sophisticated examples if they are too long to reasonably include in the README.

## Support
Tell people where they can go to for help. It can be any combination of an issue tracker, a chat room, an email address, etc.

## Roadmap
If you have ideas for releases in the future, it is a good idea to list them in the README.

## Contributing
State if you are open to contributions and what your requirements are for accepting them.

For people who want to make changes to your project, it's helpful to have some documentation on how to get started. Perhaps there is a script that they should run or some environment variables that they need to set. Make these steps explicit. These instructions could also be useful to your future self.

You can also document commands to lint the code or run tests. These steps help to ensure high code quality and reduce the likelihood that the changes inadvertently break something. Having instructions for running tests is especially helpful if it requires external setup, such as starting a Selenium server for testing in a browser.

## Authors and acknowledgment
Show your appreciation to those who have contributed to the project.

## License
For open source projects, say how it is licensed.

## Project status
If you have run out of energy or time for your project, put a note at the top of the README saying that development has slowed down or stopped completely. Someone may choose to fork your project or volunteer to step in as a maintainer or owner, allowing your project to keep going. You can also make an explicit request for maintainers.
