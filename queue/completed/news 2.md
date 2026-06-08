---
id: 2026-05-20-003
title: AUA 2026 study links recent ADHD stimulant use to a small drop in semen volume, not sperm count
created: 2026-05-20T00:00:00Z
updated: 2026-06-08T00:10:00Z
type: task
status: completed
branch: news-aua-adhd-stimulants
override: false
---

## raw prompt

News-curator draft for review by news-reviewer.
- Source: American Urological Association (Tier 1)
- Source URL: https://www.auanet.org/about-us/media-center/press-center/new-research-suggest-medications-linked-to-subtle-changes-in-semen-quality
- Published: 2026-05-17
- Summary: A study of >2,000 reproductive-aged men with ADHD, presented at the AUA 2026 Annual Meeting, found recent prescription-stimulant use was associated with a modest reduction in semen volume but no significant change in sperm concentration, motility, or morphology.
- Category: male-fertility
- Draft: ops/news-drafts/aua-2026-adhd-stimulants-semen-volume-study.md

## refined

A news entry on an AUA 2026 study (>2,000 men with ADHD) finding recent
prescription-stimulant use associated with a modest reduction in semen volume but no
significant change in sperm concentration or motility, with a verbatim Dr. Raevti Bole
quote. Source is auanet.org (Tier 1). The reassuring negative findings are the most
useful reader takeaway.

## execution plan

If revived: re-draft strictly within what the AUA press release actually states
(no specific drug names, only volume/concentration/motility/"other parameters"), then
re-review. If it can't reach the 600-word floor honestly, ship the sibling AUA
entries instead. No application code.

## from claude

**Blocked: curator withdrew the draft — the source can't support a publishable entry
without fabrication.**

On review, the draft was blocked for two traceability failures: (1) it named specific
stimulants ("methylphenidate and amphetamine-based products such as Adderall, Vyvanse,
Concerta") that the AUA release does NOT name (it says only "stimulant medications"),
and (2) it asserted morphology and total-motile-sperm-count results the release never
reports. After re-fetching the source, the curator confirmed the block and *declined to
revise*: stripping all the fabricated detail leaves a single negative-findings study of
~350–400 honest words that cannot reach the 600-word style-guide floor without
re-introducing unsupported interpretation. The curator's recommendation was to ship the
sibling AUA drafts and drop this one.

To unblock: confirm dropping this entry (curator's recommendation), or direct a
different angle. The draft was `git rm`'d from `ops/news-drafts/`.

## from peter

Do you mean to say that the summary article the AI created had details, like med names, that were not in the original article? How is that possible?

## from claude

Yes — exactly that. The AUA press release only ever says "stimulant medications"
in the generic. The draft went further and named "methylphenidate and
amphetamine-based products such as Adderall, Vyvanse, Concerta," and reported
morphology + total-motile-sperm-count results, none of which appear anywhere in
the source.

How it happens: a language model doesn't copy from the source — it generates the
most *plausible* next words given everything it has ever read. "ADHD stimulants"
co-occurs with "Adderall / Vyvanse / Concerta" millions of times in its training
data, and a semen-quality study co-occurs with "morphology / motility," so the
model confidently fills those specifics in even when the article in front of it
never stated them. That's the well-known failure mode called hallucination (or
confabulation): fluent, on-topic, and wrong. It is not lying or a bug — it's the
default behavior of the technology, which is precisely why every draft has to be
traced back to the source rather than trusted on its face.

The reassuring part: the system caught it. The 2-of-2 Tier-1 traceability review
exists for exactly this, and it did its job — the reviewer re-fetched the AUA
release, found the unsupported specifics, and blocked the draft. The guardrail
worked as designed.

Where that leaves this entry: once the fabricated detail is stripped, what
honestly remains is a single negative-findings study (~350–400 words) that can't
reach the 600-word floor without re-introducing the same unsupported
interpretation. The curator's recommendation was therefore to drop this one and
ship the sibling AUA entries instead.

**To close:** confirm dropping this entry (recommended), or point me at a
different angle you'd want to try.

## from peter
drop the entry

## from claude

**Closed 2026-06-08 — dropped, as you confirmed.** The AUA ADHD-stimulants draft
was already `git rm`'d from `ops/news-drafts/` when it was first blocked;
verified just now that nothing remains in `ops/news-drafts/` or `content/news/`
for it. Nothing to build or revert — moved to `completed/` as the record that
this entry was deliberately abandoned (source couldn't support a publishable
600-word entry without re-introducing the hallucinated specifics). The sibling
AUA entries shipped separately.