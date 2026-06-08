---
id: 2026-05-19-106
title: Create persona, test the user journey end-to-end, propose improvements
created: 2026-05-19T00:00:00Z
updated: 2026-06-02T00:00:00Z
type: task
status: blocked
branch: journey-persona-e2e-test
override: false
---

## raw prompt

create a persona and test the journey all the way through; evaluate it, consider improvements and /propose improvements that are worth it

## refined

Create one or more user personas and run the Journey feature (`/journey`) end-to-end
for each, evaluate the experience (UX, tone vs. the style guide, latency, factual
accuracy), and `/propose` any improvements worth making. Default if unspecified:
3 personas covering different presenting concerns (e.g. ED, low T, performance
anxiety), each running one full journey transcript, with findings written up and
worthwhile fixes filed as new work items.

## execution plan

1. (After unblock) Confirm Journey is callable — depends on a funded/bridged LLM.
2. Draft 3 personas (age, presenting concern, life stage, tech comfort).
3. Run each through all 8 Journey phases; capture transcripts.
4. Evaluate against UX heuristics + style-guide tone + latency + link accuracy.
5. Write up findings; `/propose` the improvements worth doing.

## from claude

**Blocked: transitively blocked on the Journey LLM dependency.**

The Journey orchestrator (`backend/src/services/journey/orchestrator.ts`)
short-circuits when there's no funded Anthropic API key (`if
(!config.anthropicApiKey)`). Per memory `project_anthropic_api_funding`, the key has
$0 balance and Peter is waiting for the 2026-06-15 free tier before funding. Item
`2026-05-21-001` (free LLM API bridge for Journey — also in this folder) is the
prerequisite that would make Journey callable; this item can't run until that
resolves.

To unblock: resolve `2026-05-21-001` (bridge LLM now vs. wait until 2026-06-15).
Optionally tell me whether you want one persona or the default set of 3.

## from peter

_(none yet)_
