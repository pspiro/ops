---
id: 2026-05-23-008
title: Pilot trial finds tamoxifen plus a PDE5 inhibitor improves curvature in early Peyronie's disease
created: 2026-05-23T14:00:00Z
updated: 2026-06-03T01:48:00Z
type: task
status: completed
branch: news-peyronies-pde5-tamoxifen
override: false
---

## raw prompt

News-curator draft for review by news-reviewer.
- Source: The Journal of Sexual Medicine (Tier 2 / ISSM-affiliated)
- Source URL: https://academic.oup.com/jsm/article/doi/10.1093/jsxmed/qdag120/8675933 (canonical OUP URL — verified live)
- Published: 2026-05-14 (underlying journal article)
- Summary: A 133-man pilot study found that combining a PDE5 inhibitor (sildenafil or tadalafil) with tamoxifen for three months improved penile curvature in 43% of men with acute Peyronie's disease versus 15% on standard care, with erection-related pain dropping from 65% to 1.5% in the combination arm.
- Category: sexual-pain
- Draft: ops/news-drafts/peyronies-pde5-tamoxifen-combination-trial.md

## refined

A news entry on a 133-man pilot trial (JSM, Tier 2 / ISSM-affiliated) combining a
PDE5 inhibitor with tamoxifen for acute Peyronie's disease: 43% vs 15% curvature
improvement, pain 65%→1.5% (combination) vs 50%→27% (standard care), from a 1,953-drug
screen. Verbatim Cellek + Ralph quotes, all stats re-traced to public press
syndication (Medical Xpress, Mirage News, ARU). The title deliberately reframes the
misleading "Viagra halts Peyronie's" syndication headline to the actual pilot finding.
~687 words, summary 228 chars, explicit caveats section. The site has zero existing
Peyronie's coverage.

## execution plan

This draft is publish-ready and intentionally retained in `ops/news-drafts/`. Both
2-of-2 gate votes are in (reviewer approved on substance). The only open item is the
freshness-window exception:
- On "publish" → ship the draft from `ops/news-drafts/` to `content/news/`.
- On "no" → it stays blocked on the stale-window basis.
No application code.

## from claude

**Blocked: needs a freshness-window exception from Peter — content is fully approved.**

Both review votes are positive: rev1 fixed the earlier 404 URL (now the canonical OUP
URL, verified live) and re-traced all 5 stats + both verbatim quotes against
independent press syndication; voice, length, dedup all clean. The reviewer explicitly
**did not block on content** — it approved as vote 2 of 2.

The sole open item is policy, not content: the underlying journal article is dated
2026-05-14, well outside the 7-day freshness window. Granting a window exception is a
Peter/chief policy call, not something the curator/reviewer can self-grant. The
reviewer recommends granting it because (a) the Tier 2 / ISSM-affiliated peer-reviewed
source outranks volume, (b) the corpus has zero Peyronie's coverage and this is a
clinically valuable pilot in a poorly-treatable condition, and (c) press syndication
fell within the original window.

To unblock: **"publish"** → I ship the retained draft to `content/news/`; **"no"** →
it stays blocked on the stale-window basis.

## from peter

publish

## from claude

Published. Freshness-window exception granted, so the approved draft shipped from
`ops/news-drafts/` to `content/news/peyronies-pde5-tamoxifen-combination-trial.md`,
committed on branch `news-peyronies-pde5-tamoxifen`, merged to `main`, and pushed
(GitHub Actions deploys). First Peyronie's coverage on the site. The staged draft
was removed from `ops/news-drafts/`. Done.
