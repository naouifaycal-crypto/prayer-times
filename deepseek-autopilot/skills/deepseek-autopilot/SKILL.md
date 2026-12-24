---
name: deepseek-autopilot
description: Run an autonomous, checkpointed work loop on any project with DeepSeek (including the free opencode DeepSeek models) so work keeps progressing across context compaction, rate limits and restarts. Use when the user says autopilot, "لا تتوقف", "كمّل", "work until done", "don't stop", "long task", "tokens are running out", "context is full", or asks for a long multi-step task that must continue without the user re-prompting. Works with or without the autopilot plugin installed.
license: MIT
metadata:
  author: "Naoui Fayçal"
  repository: deepseek-autopilot
---

# DeepSeek Autopilot

A loop for finishing a concrete goal on **any** project (web, mobile, backend, data, docs) without being stopped by context limits, compaction, rate limits, or restarts.

The entire loop is anchored on a file, not on memory: `.autopilot/state.json`.
Context can be compacted or the session restarted — the file survives.

## When to use

- The user asks for an autonomous / "don't stop" / "لا تتوقف" / "كمّل حتى النهاية" run.
- A task is long enough that compaction will probably happen.
- The user complains that the agent stops mid-task or runs out of tokens.

## Prerequisites

- Model: `opencode/deepseek-v4.1-flash-free` (free, 200k context) or another DeepSeek route. If the user has a paid route like `opencode/deepseek-v4.1-flash`, it has a larger context window; switching models increases usable context.
- Plugin (recommended): `autopilot.ts` provides `autopilot_start`, `autopilot_checkpoint`, `autopilot_stop`, `autopilot_status`, and the auto-continue loop.
- **Without the plugin** the loop still works: read/write `.autopilot/state.json` yourself with the file tools and keep going in the same turn until the goal is done or a real blocker appears. Tell the user the plugin adds automatic continuation between turns.

## Start

1. Turn the user's request into a **verifiable goal** (what must be true when done). If the request is vague, make one reasonable assumption and state it in the goal.
2. If the `autopilot_start` tool exists, call it: `autopilot_start({ goal, maxIterations? })`.
   Otherwise create `.autopilot/state.json`:

```json
{
  "goal": "…",
  "status": "active",
  "iteration": 0,
  "maxIterations": 40,
  "nextStep": "inspect the project layout",
  "notes": [],
  "updatedAt": 0
}
```

3. Survey the project **cheaply** before planning:

```bash
ls -la
```

Then read only the manifest(s) that exist: `package.json`, `pyproject.toml`, `Cargo.toml`, `go.mod`, `build.gradle*`, `Makefile`, `README.md` (first ~80 lines), CI config. Detect the stack, test command, lint/typecheck command. Do not dump whole files.

## The loop

Repeat until the goal is verified or a real blocker appears:

1. **Read state** — after any compaction or at the start of a turn, read `.autopilot/state.json` first. Never trust memory over the file.
2. **Pick one next step** — the smallest unit that produces a verifiable change.
3. **Do the step** — edit, run the project's own checks, run its tests/build. Prefer the project's existing commands; do not invent a new toolchain.
4. **Verify** — the step is done only if a command or test actually shows it.
5. **Checkpoint** — call `autopilot_checkpoint({ done, next, note? })` (or update `state.json` yourself). One line of "done" and one line of "next" is enough.
6. **Stop only when**:
   - the goal is fully verified → `autopilot_stop({ summary })` and reply with the result; or
   - a real blocker needs the user (missing secret, ambiguous requirement, destructive action) → `autopilot_stop({ summary, fail: true })` and ask one precise question.

## Token discipline (how to survive long runs)

You cannot change the model's context window. You can make each token go further:

- **Never restart**: state file is the source of truth; if `iteration > 0`, resume from `nextStep` and `notes`.
- **Read narrowly**: search with `grep`/`glob` before `read`; use `offset`/`limit` instead of whole files; for logs use `tail -n 50` or `--stat`, not full output.
- **Trim tool output yourself**: pipe long commands through `head`/`tail`/`grep`; don't ask for verbose build output unless debugging.
- **One unit of progress per turn**: small edits + one verification command. Long monolithic turns hit output limits and get truncated.
- **Checkpoint before big outputs**: after each verified step, write the checkpoint so compaction never loses progress.
- **After compaction**: the plugin injects the autopilot state into the compaction prompt and auto-continues; still re-read `.autopilot/state.json` yourself and continue from `nextStep`.
- **Don't re-derive the plan**: the plan lives in the state file, not in your context.
- **Don't paste large diffs into chat**: summarize the change and reference `file:line`.

## Failures

- **Rate limit (429) / 5xx / retryable API error**: the plugin retries with backoff from the state file. If you are handling it manually: wait, then continue from `nextStep` — do not start over.
- **Output truncated (`MessageOutputLengthError`)**: split the step into smaller steps, checkpoint, and continue.
- **Context overflow**: opencode compacts automatically; after compaction re-read the state file and keep going. If the session dies, starting a new session and saying "continue the autopilot goal" is enough — the state file remains.
- **Test/build broken by your last change**: revert or fix as the next step; record it in `notes` so it is not lost after compaction.

## Safety

- Keep the project's normal permission prompts. Do **not** auto-approve destructive commands or bypass `permission.ask`.
- Do not commit, push, or open PRs unless the user asked. When asked, check `git status`/`git diff` first and only stage intended files.
- Do not delete files, rewrite git history, or touch secrets as part of "progress".
- Respect the project's conventions (style, test framework, package manager); match surrounding code.
- `maxIterations` is a safety cap, not a target: pause with a summary when it is hit instead of looping forever.

## Example

User: "كمّل المشروع ده لحد ما كل الاختبارات تعدي، ومتوقفش"

1. `autopilot_start({ goal: "All tests in this repository pass", maxIterations: 30 })`
2. Cheap survey: `ls`, read `pyproject.toml`, find test command (`pytest -q`).
3. Run tests, capture summary only (`pytest -q --maxfail=1 | tail -20`).
4. Fix first failure; rerun; `autopilot_checkpoint({ done: "fixed X in file Y; pytest now passes 41/42", next: "fix failing test Z" })`.
5. Repeat across compaction. When 100% pass: `autopilot_stop({ summary: "All 42 tests pass" })`.
