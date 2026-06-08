---
id: 2026-06-04-010
title: STD coverage — detailed Option B proposal (sub-pages under the STIs hub)
created: 2026-06-04T20:05:00Z
updated: 2026-06-08T00:25:00Z
type: question
status: completed
branch:
override: false
---

## raw prompt

I asked a while back about how we could incorporate information on all the stds; did we decide anything about that?

## refined

Peter reviewed the 2026-05-20 research (4 options) and directed: **expand on
Option B** (per-STI sub-pages under the STIs hub) into a detailed proposal,
written into this document — **no build work yet**. The proposal below is the
deliverable; Peter approves, amends, or rejects it before anything is filed as
buildable tasks.

## execution plan

_(on approval, this becomes 3 filed work items — see "Rollout" below)_

## from claude

You asked, earlier in this thread, whether we ever decided how to cover all the
STDs — answer: researched 2026-05-20, Option B recommended, never decided.

## from peter

Let's expand on choice B. Create a detailed proposal as a response in this document, but don't start work on it yet.

## from claude

# Option B — Detailed proposal: per-STI sub-pages under the STIs hub

**One sentence:** `stis-testing` stays the single "STIs & Testing" entry in the
health sidebar, but each of the 10 infections it currently squeezes into a
3-line subsection gets its own full page at `/health/stis/<slug>`, served from
`content/topics/stis/<slug>.md` — same template, same voice, same footnote
system as every other topic page.

## 1. What exists today (the base we build on)

`content/topics/stis-testing.md` already carries 10 per-STI subsections twice
(once under overview, once under treatment): Chlamydia, Gonorrhoea, Syphilis,
HIV, Herpes, HPV, Hepatitis B, Mpox, M. genitalium, Trichomoniasis — each ~2–3
sentences. That's the seed content. `genital-warts` is already its own
top-level topic and **stays where it is** (established URL; people search for
it by name); the HPV sub-page cross-links to it.

## 2. URL & file structure

| Thing | Value |
|---|---|
| Hub (unchanged URL) | `/health/stis-testing` |
| Sub-pages | `/health/stis/chlamydia`, `/health/stis/gonorrhoea`, `/health/stis/syphilis`, `/health/stis/hiv`, `/health/stis/herpes`, `/health/stis/hpv`, `/health/stis/hepatitis-b`, `/health/stis/mpox`, `/health/stis/mycoplasma-genitalium`, `/health/stis/trichomoniasis` |
| Content files | `content/topics/stis/<slug>.md` — same frontmatter + section format as any topic file |
| Sidebar | **Unchanged** — STIs & Testing remains one row; sub-pages are reached from the hub (and from inline links) |

## 3. Backend (small, additive)

- **Loader**: new `stiSubtopics` loader in `backend/src/lib/topicContent.ts`
  (or a sibling `stiContent.ts`) that reads `content/topics/stis/*.md` at
  startup with the same parsing (`mdH3ToHtml`, footnotes block). Keyed by slug.
- **API**: two routes mirroring the existing topic routes —
  `GET /sexual-health/stis` (list: slug, title, tagline, keyStatistic) and
  `GET /sexual-health/stis/view/:slug` (full page data). Same `TopicData`
  shape from `shared/types` — **no new types, no schema change, no DB
  involvement** (file-based like everything else).
- **Tests**: extend the existing sexual-health route tests with the two new
  endpoints (mocked FS or fixture files, consistent with current test style).

## 4. Frontend (one new route, one reused component)

- **Route**: `<Route path="/health/stis/:subSlug" …>` in `App.tsx`.
- **Component**: reuse `SexualHealthTopicPage` with a `subTopic` flag (or a
  thin wrapper) — only differences: it fetches from `/sexual-health/stis/...`,
  renders a "← STIs & Testing" breadcrumb back to the hub, and keeps the
  sidebar highlighting "STIs & Testing".
- **Hub page**: `stis-testing.md` keeps its testing/window-period/prevention
  content but each per-STI subsection shrinks to ~2 sentences + a "Full
  guide →" link. Optionally a card grid at the top of the overview (10 cards:
  name + one-line hook) — I'd do the simple inline links first, card grid as a
  later polish.

## 5. Content plan — the 10 pages

Every page uses the standard topic template (`keyStatistic`, `overview` with
`<h3>` subsections, `didYouKnow`, `strategies`, `medication` where treatment
exists, `## footnotes`), ~700–900 words, Tier 1 sourced (CDC detailed fact
sheets exist for every one; WHO for mpox/HSV; plus AUA/NIH where relevant).
Standard `overview` skeleton per STI:

1. What it is + how common (CDC surveillance numbers)
2. Symptoms in men — including "often none" where true (chlamydia, HPV…)
3. How it spreads
4. Testing — what test, what sample, window period
5. Treatment — curable (bacterial/parasitic) vs manageable (viral), one
   paragraph, no dosing
6. Partners & reinfection — notification, retesting intervals
7. When to see a doctor

Per-page angles worth calling out: **HIV** gets PrEP/PEP coverage (awareness
level, no prescribing language); **herpes** leans on the stigma-vs-reality gap
(the topic the audience quietly worries about most); **HPV** covers vaccination
through age 45 + cross-links genital-warts; **hep B** centres vaccination;
**M. genitalium** covers why it's underdiagnosed and resistance-aware
treatment; **mpox** is written as "current status" with a dated framing so it
ages gracefully.

`personalStory` sections: only where a researched composite is feasible
(herpes and HIV are strong candidates — abundant public testimony); omit
elsewhere rather than fabricate. Per the established rule.

## 6. Affiliate panels

Sub-pages inherit the topic-page panel logic by slug: the **Wisp non-Rx
at-home STI testing** panel (your approved repositioning) fits chlamydia,
gonorrhoea, trichomoniasis, herpes, HIV; the **Zocdoc see-a-doctor** panel
everywhere. No Hims anywhere (gated off). FTC disclosure unchanged.

## 7. SEO

Each page gets `metaDescription` + canonical URL; hub gains descriptive links
(crawlable). This is the site's biggest untapped intent surface — "chlamydia
symptoms men" class queries — and per the stats report, current SEO traffic is
~zero, so these 10 indexable pages are the first real SEO play.

## 8. Rollout — 3 work items, sequential

| # | Item | Risk | Scope |
|---|---|---|---|
| 1 | Plumbing: loader + 2 API routes + route/component + breadcrumb + tests | medium | ~half a day; ships with 2 pilot pages (chlamydia, herpes) |
| 2 | Content batch: remaining 8 pages, written against CDC/WHO fact sheets, footnoted, fact-check pass per page | content/low | the long pole; each page reviewed like a news entry (full traceability) |
| 3 | Hub rewrite: shrink per-STI subsections to teasers + links; optional card grid | low | small |

Pilot-first means you can see two real pages and veto the pattern before 8 more
get written.

## 9. Open decisions for you (defaults applied if you just say "go")

1. **Pilot pair** — chlamydia + herpes? *(default: yes — one curable/common, one chronic/stigmatised)*
2. **Card grid on the hub** vs plain inline links *(default: inline links first)*
3. **personalStory on herpes/HIV pages** *(default: yes, researched composites)*
4. **Mpox included** despite its episodic news cycle *(default: yes, with dated framing)*

**Nothing has been built.** Reply "go" (or amend any of §9) and I'll file the
three work items; rollout item 1 lands first for your look at the pilot pages.

---

*Housekeeping note (wave startup):* the working tree was dirty when this wave
began — an uncommitted **deletion of
`docs/reports/security-incident-postcss-malware-2026-06-04.md`**. Per the new
rule it was parked on branch `wip/2026-06-05-1654` (the report is still safe on
`main`). Details + what to do with it are in queue item `2026-06-05-006`.

## from peter

1. **Pilot pair** — chlamydia + herpes? _(default: yes — one curable/common, one chronic/stigmatised)_
   >> ok
2. **Card grid on the hub** vs plain inline links _(default: inline links first)_
   >> let's do cards
3. **personalStory on herpes/HIV pages** _(default: yes, researched composites)_
   >> No personalStory; also, I don't think we display personalStory text anymore, anywhere; if that's true, /propose a task to remove them
4. **Mpox included** despite its episodic news cycle _(default: yes, with dated framing)_

## from claude

**Completed 2026-06-08 — proposal approved, broken into filed work.** Decisions
locked: pilot = **chlamydia + herpes**; hub = **card grid**; **no personalStory**
anywhere; **mpox in scope** (default kept) for the later batch.

Two queue items filed:

- **`2026-06-08-001`** — STI sub-pages **pilot**: backend loader + 2 routes,
  the `/health/stis/:slug` frontend route with breadcrumb, the two pilot pages
  (chlamydia, herpes — Tier 1 sourced, no personalStory), and the hub converted
  to a card grid. This is rollout item 1; you'll see two real pages and can veto
  the pattern before the remaining 8 are written. Items 2 (the other 8 pages)
  and 3 (full hub rewrite) get filed once you've reviewed the pilot.
- **`2026-06-08-002`** — **remove personalStory**: confirmed it's displayed
  nowhere (zero frontend refs; only the backend loader + shared type + 6
  markdown sections), so it's a clean dead-feature removal, as you asked.

This proposal item is now closed; the build happens under the two filed tasks.
