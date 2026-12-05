---
name: port-version
description: 'Port Even More Instruments (multiloader) to one new Minecraft version, unattended, against the Genshin Instruments build of that version - coordinate a porting subagent and a testing subagent in the main checkout, fix what they find, and report to the port-master session (GI''s), which builds GI and EMI and bridges every GI problem. Use when port-master or Stav asks to port EMI to a Minecraft version, e.g. "/port-version 1.21.1", or to fix a ported version ("/port-version fix 1.21.1: <failure>").'
argument-hint: "[MC version | fix <version>: <failure> | resume <version>]"
---

# Port EMI to a new Minecraft version

Target: `$ARGUMENTS`. This repo is porting-only: no features, no unrelated fixes while porting.

## How this runs

- **Unattended.** Stav starts the run, goes to sleep, and reviews every ported version in the
  morning. Nobody answers questions during the run: decide, write the decision down, and keep going.
- **You are the coordinator, not the porter.** You don't edit code yourself. For one version N you
  run a **porting subagent** (section 3), then a **testing subagent** (section 4), then fix
  subagents for what they find, one at a time, all in the main checkout.
- **Master.** The `port-master` session started you; its skill lives in the Genshin Instruments repo
  (`~/IdeaProjects/Genshin-Instruments-Multiloader/.claude/skills/port-master/SKILL.md`). It ports GI
  one version ahead of you, builds GI N and publishes it to Maven local before opening you, and
  builds EMI N after you're done (production and sources jars, GameTests, server boot next to GI's
  jar); you don't build releases.
- **The master is your only bridge to GI.** Never edit, build or publish the GI repo, and never read
  its working tree as N's GI: its checkout is already on the next version. GI N's facts come from the
  master: its first message gives GI N's report (API breaks and what EMI must adapt to) and the GI
  version string it published. When a GI API EMI needs is missing or broken for N, report it to the
  master (what, where, the error, the log path) and wait: it routes the fix to GI, rebuilds and
  republishes GI N, and tells you to carry on. Work on unrelated parts meanwhile if there are any.
- Report to the master with `SendMessage` (name `port-master`, or the name it gives you): when N is
  committed, when tests are done, and when you're **done**, with the final report (section 5).
  Answer its questions, and treat failures it sends as fix requests. Don't end the session yourself:
  after confirming done, wait; the master closes your terminal. With no master (`ListAgents` shows
  none), give the final report to Stav and stop; GI problems then go in the report, unfixed.
- Spawn subagents with the `Agent` tool (`general-purpose`, `run_in_background: true`), never with
  `isolation: "worktree"`. Give each a self-contained brief: point it to this file's brief section,
  the version pair, the branch, GI N's report and the rules below. You're re-invoked when they
  finish; don't poll.
- **Main checkout only** (`~/IdeaProjects/Even-More-Instruments-Multiloader`), never a worktree: the
  machine is unattended, and IntelliJ needs a human to confirm opening a new project, so only the
  main checkout has an IDE. One subagent at a time uses it.

## 1. Target

- `fix <version>: <failure>` → skip to section 2 step 4 for that version and failure.
- `resume <version>` → an earlier session for that version died. Read branch N's commits, `git
  status` and the docs' test sections to see how far it got, then continue from that step. Ask the
  master for GI N's report again if this session doesn't have it.
- A version → port to it. EMI follows GI: GI N must already be published to Maven local
  (`~/.m2/repository/com/cstav/genshinstrument-common-<N>`). If it isn't, tell the master and wait.
- No arguments (Stav ran it by hand) → the oldest GI version branch
  (`git -C ~/IdeaProjects/Genshin-Instruments-Multiloader branch -a`) that has no EMI branch here and
  whose GI build is in Maven local. If there is none, say there is nothing to port and stop.
- The source version S is the newest version branch below N (`1.20.1` is the default branch).
- **Loaders:** the same as GI N ships: from 1.21 on, **Fabric + NeoForge, no Forge** (Stav's
  decision, 2026-12-05; 1.20.1 keeps Forge). The `forge` module becomes a `neoforge` module.

## 2. Steps

1. **Port.** Start the porting subagent for S → N. When it's done, `./gradlew build` passes and N is
   committed locally; tell the master.
2. **Test.** Start the testing subagent on branch N.
3. **Record.** Have the testing subagent's doc text committed on branch N, and update the
   `pending-ingame-tests` memory (GI's project memory,
   `~/.claude/projects/-home-stavlpc-IdeaProjects-Genshin-Instruments-Multiloader/memory/`, it lists
   both mods) with what Stav must still check by hand.
4. **Fix.** Each failure (from tests, or sent by the master) goes to a fix subagent: on branch N,
   fix, rebuild, re-run the failed checks, commit; then carry the fix onto every later version branch
   that exists (cherry-pick, adapting it where the APIs differ), building each. Leave the checkout on
   the branch it was on. A failure caused by GI goes to the master instead (see above).
5. **Done.** Report to the master and wait (or report to Stav and stop).

## 3. Porting subagent brief

Port EMI from version S (branch S) to version N, on a new branch N in the main checkout
(`git switch -c N S` from a clean tree; no other branches). Read `CLAUDE.md`, `docs/MIGRATION_PLAN.md`,
`docs/IN_GAME_TESTS.md` and GI's `docs/PORT_TESTING.md`
(`~/IdeaProjects/Genshin-Instruments-Multiloader/docs/PORT_TESTING.md`, read it with `git show
1.20.1:docs/PORT_TESTING.md` there; it applies to EMI too) first.

**JDK:** the target's Java version (1.20.5+ needs Java 21, 26.1+ Java 25). Set `java_version` in
`gradle.properties` and update the JDK note in `CLAUDE.md` for the branch.

**GI dependency.** GI N comes from Maven local only, as the master published it:
`com.cstav:genshinstrument-<common|fabric|neoforge>-<N>` at the version string the master gave.
Update the artifact names in the build files and `genshinstrument_version(_range)` in
`gradle.properties`. Adapt EMI to every GI API break in GI N's report. Don't touch the GI repo: a
missing or broken GI API is reported back to the coordinator (it goes to the master), not worked
around in EMI.

**Porting material.** Use the `web-fetch` agent for pages. Cover **every version step** between S
and N (for 1.20.1 → 1.21.1: 1.20.2, 1.20.3/4, 1.20.5/6, 1.21, 1.21.1), not just the last one.

- Forge primers: https://docs.minecraftforge.net/en/latest/legacy/porting/ (also covers vanilla changes).
- Fabric: https://docs.fabricmc.net/develop/porting/ (plus the per-version Fabric blog posts it links).
- NeoForge primers: https://docs.neoforged.net/primer/docs/ (vanilla + NeoForge changes per version).
- MultiLoader template: its branch for N, for `buildSrc`, Gradle plugins and the NeoForge module
  layout. Architectury: the API line for N (Architectury 13 = 1.21.1). Match GI N's `buildSrc` and
  dependency versions where they overlap: the master's report has them.
- Dependency versions for N: Fabric loader + API, NeoForge, Parchment (if it exists for N),
  Architectury. Pick from their own sites/Maven, not from memory. Create for N decides only whether
  the Create recipes can still load; it's an optional data integration, not a code dependency.

**Donor repos.** The archived per-loader repos have version branches, and their diff between
versions is the best map of what EMI itself had to change:

| Donor | Local clone | Remote |
|---|---|---|
| Forge | `~/IdeaProjects/Even-More-Instruments` | `StavWasPlayZ/Even-More-Instruments` |
| Fabric | `~/IdeaProjects/Even-More-Instruments-Fabric` | `StavWasPlayZ/Even-More-Instruments-Fabric` |
| NeoForge | not cloned: clone into the scratchpad | `StavWasPlayZ/Even-More-Instruments-NeoForge` |

Check with `git ls-remote --heads <remote>` which branches exist (as of 2026-12-05 Forge and Fabric
have `1.21.1` and none go past it; NeoForge has only `master`, which is 1.21.1). Diff each donor's
S-era branch against its N-era branch for the EMI-specific changes (looper and record data,
networking payloads, data components, mixins, rendering). Donors are older than this repo: never
copy a donor file over a multiloader one, port the change into the current code, and keep every fix
recorded in `docs/IN_GAME_TESTS.md` and `docs/MIGRATION_PLAN.md`. Diff the NeoForge module's wiring
against the NeoForge donor the way `MIGRATION_PLAN.md` did the Forge one.

**Porting rules.**
- Order: build files and versions → common (main, then client) → Fabric → NeoForge → tests →
  `tools/test-driver` (it needs a NeoForge counterpart of its Forge parts).
- Keep the architecture rules in `CLAUDE.md`: mixins fire events or call one method, server code
  reaches the client through `ClientBridge`, loader specifics through Architectury or
  `platform/Services`, the looper's notes only through `LooperChannel`.
- Mod data on players and block entities (`IModDataHelper`): Fabric's NBT injector mixins and the
  NeoForge backing must still copy on save and load. Check whether NeoForge N still has Forge's
  `getPersistentData()` on players and block entities; where it doesn't, use its data attachments,
  keeping S's saved data readable.
- Data that changes format (record and looper NBT → data components, data-pack folder renames,
  burned records in data packs) stays save compatible with S's worlds and records where the game
  allows; note anything that can't. Records carry the most player data: treat them first.
- Keep `PROTOCOL_VERSION` refusing mismatched EMI versions at login on every loader; bump it if the
  wire format changes.
- Changes to EMI's own public API: list each one for the changelog (`~/Documents/Changelogs`, see the
  `changelog-scope` memory in GI's project memory).
- Linting: try `get_file_problems` (warnings included) on changed files; if the IntelliJ MCP is
  unreachable, don't wait: use the build's compiler warnings and read your diff against the repo
  conventions (braces, `I` prefix, `{@link}` imports, suppress real false positives).
- Keep a list of the `PORT_TESTING.md` section 3 rows the S → N changes touch, with the reason.

**Done means:** `./gradlew build` passes; the full diff self-reviewed; committed **locally** on branch
N (Conventional Commits, prose body, attribution trailer), with a pure relocation (e.g. `forge/` →
`neoforge/`) as its own 100% renames commit first. Don't push: Stav reviews the branches in the
morning, then they're pushed. Report the commits, dependency versions, donor findings, GI API breaks
adapted to, GI problems found, EMI API changes, the section 3 rows and anything left undone.

## 4. Testing subagent brief

Test version N on branch N in the main checkout, with the target JDK, against GI N from Maven local.
Don't change code: report failures, and say which ones look like GI's. The build and unit tests
already passed, and the master runs the Fabric GameTests and the production server boot; run only
the in-game tests that are relevant:

- **Smoke test** on every loader N ships for (mandatory every port), from `docs/IN_GAME_TESTS.md`:
  launch and creative tabs (E1); every EMI instrument opens and plays a note (E2); record a few notes
  through the record button and play them back on a looper (E3, E4); a looper with a record survives
  save and reload (E5); dedicated server with two clients, one hears the other's looper (E6); the
  Create recipes load with Create, and no `Parsing error` without it (E7, if Create exists for N).
- The `PORT_TESTING.md` section 3 rows the porter listed, re-running the matching `IN_GAME_TESTS.md`
  sections.
- Not the GameTests and not E9 (human only: list those).

Driving: `tools/test-driver` (README), clients on Hyprland workspace 9 in dwindle (`start-client.sh`
default), servers with `nogui`, root steps through `pkexec`. Results and generated files go to the
scratchpad or gitignored folders, no environment dumps, driver jars removed from `run/mods`
afterwards, and a clean `git status`. Report results per check (PASS / FAIL with evidence / HUMAN /
BLOCKED), plus the text to add to `docs/IN_GAME_TESTS.md`: a new section for N, with which section 3
rows applied to N and why.

## 5. Final report

To the master (and so to Stav's morning review): the branch and its commits, loaders and
dependency versions (GI N's included), what the donors contributed, section 3 rows applied, build and
in-game test results (with HUMAN / BLOCKED items), fixes and where they were carried, GI problems
sent to the master and how they settled, EMI API changes for the changelog, and anything unfinished.
Nothing is pushed.
