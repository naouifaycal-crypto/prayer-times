// deepseek-autopilot — created by Naoui Fayçal — MIT License
import type { Plugin } from "@opencode-ai/plugin"
import { tool } from "@opencode-ai/plugin"
import fs from "node:fs"
import path from "node:path"

const STATE_DIR = ".autopilot"
const STATE_FILE = "state.json"
const DEFAULT_MAX_ITERATIONS = 40
const CONTINUE_DELAY_MS = 1200
const MAX_NOTE_CHARS = 400
const MAX_NOTES = 12

type AutopilotStatus = "idle" | "active" | "paused" | "done"

type AutopilotState = {
  goal: string
  status: AutopilotStatus
  iteration: number
  maxIterations: number
  sessionID?: string
  nextStep?: string
  notes: string[]
  updatedAt: number
}

function statePath(dir: string) {
  return path.join(dir, STATE_DIR, STATE_FILE)
}

function readState(dir: string): AutopilotState | null {
  try {
    const parsed = JSON.parse(fs.readFileSync(statePath(dir), "utf8"))
    if (!parsed || typeof parsed !== "object" || typeof parsed.goal !== "string") return null
    return {
      goal: parsed.goal,
      status: parsed.status ?? "idle",
      iteration: Number(parsed.iteration ?? 0),
      maxIterations: Number(parsed.maxIterations ?? DEFAULT_MAX_ITERATIONS),
      sessionID: parsed.sessionID,
      nextStep: parsed.nextStep,
      notes: Array.isArray(parsed.notes) ? parsed.notes : [],
      updatedAt: Number(parsed.updatedAt ?? 0),
    }
  } catch {
    return null
  }
}

function writeState(dir: string, state: AutopilotState) {
  state.updatedAt = Date.now()
  fs.mkdirSync(path.join(dir, STATE_DIR), { recursive: true })
  fs.writeFileSync(statePath(dir), JSON.stringify(state, null, 2) + "\n", "utf8")
}

function trimNote(note: string) {
  const clean = note.replace(/\s+/g, " ").trim()
  return clean.length > MAX_NOTE_CHARS ? clean.slice(0, MAX_NOTE_CHARS) + "…" : clean
}

function pushNote(state: AutopilotState, note: string) {
  state.notes.push(trimNote(note))
  state.notes = state.notes.slice(-MAX_NOTES)
}

export const DeepSeekAutopilot: Plugin = async (input) => {
  const { client } = input
  let stateDir = input.directory
  const timers = new Map<string, ReturnType<typeof setTimeout>>()
  const errorAttempts = new Map<string, number>()

  const log = (message: string) => {
    try {
      fs.mkdirSync(path.join(stateDir, STATE_DIR), { recursive: true })
      fs.appendFileSync(
        path.join(stateDir, STATE_DIR, "autopilot.log"),
        `[${new Date().toISOString()}] ${message}\n`,
        "utf8",
      )
    } catch {}
  }

  const continueText = (state: AutopilotState, reason: string, iteration: number) => {
    const lines = [
      `AUTOPILOT CONTINUE (iteration ${iteration}/${state.maxIterations}) — ${reason}.`,
      `Goal: ${state.goal}`,
      state.nextStep
        ? `Next step from the last checkpoint: ${state.nextStep}`
        : `No next step recorded. Read ${STATE_DIR}/${STATE_FILE} and pick the next unfinished step.`,
      `Rules: read ${STATE_DIR}/${STATE_FILE} first and continue from the checkpoint; never restart work that is already done. Keep tool output small, make one verified unit of progress, then call autopilot_checkpoint. Call autopilot_stop when the goal is fully done and verified.`,
    ]
    return lines.join("\n")
  }

  const scheduleContinue = (sessionID: string, delayMs: number, reason: string) => {
    if (timers.has(sessionID)) return
    const timer = setTimeout(async () => {
      timers.delete(sessionID)
      const state = readState(stateDir)
      if (!state || state.status !== "active" || state.sessionID !== sessionID) return
      if (state.iteration >= state.maxIterations) {
        state.status = "paused"
        pushNote(state, `paused: maxIterations (${state.maxIterations}) reached`)
        writeState(stateDir, state)
        log(`paused session ${sessionID}: maxIterations reached`)
        return
      }
      state.iteration += 1
      writeState(stateDir, state)
      const text = continueText(state, reason, state.iteration)
      log(`continue #${state.iteration}/${state.maxIterations} for ${sessionID}: ${reason}`)
      try {
        await client.session.promptAsync({
          path: { id: sessionID },
          body: { parts: [{ type: "text", text }] },
        })
      } catch (err) {
        log(`promptAsync failed for ${sessionID}: ${String(err)}`)
      }
    }, delayMs)
    timers.set(sessionID, timer)
  }

  return {
    config: async (cfg) => {
      const c = cfg as any
      if (!c.compaction) c.compaction = { auto: true }
      if (!c.tool_output) c.tool_output = { max_lines: 200, max_bytes: 8192 }
    },

    tool: {
      autopilot_start: tool({
        description:
          "Start an autonomous autopilot goal for this session. Writes .autopilot/state.json and enables automatic continuation until the goal is done, stopped, or hits maxIterations.",
        args: {
          goal: tool.schema
            .string()
            .describe("Concrete, verifiable goal for the agent (what must be true when done)."),
          maxIterations: tool.schema
            .number()
            .int()
            .min(1)
            .max(500)
            .optional()
            .describe("Safety cap on auto-continue turns (default 40)."),
        },
        async execute(args, context) {
          stateDir = context.directory
          const goal = args.goal.trim()
          if (goal.length < 8) {
            return "autopilot_start: goal is too short; describe a concrete, verifiable goal."
          }
          const state: AutopilotState = {
            goal,
            status: "active",
            iteration: 0,
            maxIterations: args.maxIterations ?? DEFAULT_MAX_ITERATIONS,
            sessionID: context.sessionID,
            notes: [],
            updatedAt: Date.now(),
          }
          writeState(stateDir, state)
          log(`started session ${context.sessionID}: ${goal}`)
          return `autopilot started: "${goal}" (maxIterations=${state.maxIterations}). Work in small verified steps and call autopilot_checkpoint after each one.`
        },
      }),

      autopilot_checkpoint: tool({
        description:
          "Save progress to .autopilot/state.json so work survives context compaction and restarts. Call after every verified unit of work.",
        args: {
          done: tool.schema.string().describe("What you just completed and verified."),
          next: tool.schema
            .string()
            .optional()
            .describe("The next concrete step to execute."),
          note: tool.schema
            .string()
            .optional()
            .describe("Blocker, decision, or context needed after compaction."),
        },
        async execute(args, context) {
          stateDir = context.directory
          const state = readState(stateDir)
          if (!state) return "autopilot_checkpoint: no autopilot state found. Call autopilot_start first."
          pushNote(state, `DONE: ${args.done}`)
          if (args.note) pushNote(state, `NOTE: ${args.note}`)
          if (args.next !== undefined) state.nextStep = trimNote(args.next)
          writeState(stateDir, state)
          return `checkpoint saved (iteration ${state.iteration}/${state.maxIterations}). Next: ${
            state.nextStep ?? "choose the next unfinished step"
          }`
        },
      }),

      autopilot_stop: tool({
        description:
          "Stop the autopilot loop for this project (marks the goal done). Call when the goal is fully achieved and verified, or when a real blocker needs the user.",
        args: {
          summary: tool.schema
            .string()
            .optional()
            .describe("What was achieved, or the blocker that requires the user."),
          fail: tool.schema
            .boolean()
            .optional()
            .describe("Set true if stopping due to a blocker instead of completion."),
        },
        async execute(args, context) {
          stateDir = context.directory
          const state = readState(stateDir)
          if (!state) return "autopilot_stop: no autopilot state found."
          state.status = args.fail ? "paused" : "done"
          state.nextStep = undefined
          pushNote(state, `${args.fail ? "BLOCKED" : "STOP"}: ${args.summary ?? state.goal}`)
          writeState(stateDir, state)
          log(`stopped session ${state.sessionID}: ${args.summary ?? state.goal}`)
          return `autopilot ${args.fail ? "paused" : "done"}: ${args.summary ?? state.goal}`
        },
      }),

      autopilot_status: tool({
        description: "Read the current autopilot goal, status, iteration count and recent notes from .autopilot/state.json.",
        args: {},
        async execute(_args, context) {
          stateDir = context.directory
          const state = readState(stateDir)
          if (!state) return "autopilot_status: no autopilot state in this project."
          return JSON.stringify(state)
        },
      }),
    },

    event: async ({ event }) => {
      if (!event || typeof event !== "object") return
      const type = (event as any).type
      const props = (event as any).properties ?? {}

      if (type === "session.idle") {
        const sessionID = props.sessionID
        if (!sessionID) return
        const state = readState(stateDir)
        if (!state || state.status !== "active" || state.sessionID !== sessionID) return
        errorAttempts.delete(sessionID)
        scheduleContinue(sessionID, CONTINUE_DELAY_MS, "session became idle before the goal was finished")
        return
      }

      if (type === "session.error") {
        const sessionID = props.sessionID
        if (!sessionID) return
        const state = readState(stateDir)
        if (!state || state.status !== "active" || state.sessionID !== sessionID) return
        const err = props.error
        const name = err?.name
        const status = err?.data?.statusCode
        const retryable =
          name === "MessageOutputLengthError" ||
          name === "UnknownError" ||
          name === "ContextOverflowError" ||
          (name === "APIError" &&
            (err?.data?.isRetryable === true ||
              status === 429 ||
              status === 500 ||
              status === 502 ||
              status === 503 ||
              status === 504))
        if (!retryable) return
        const attempt = (errorAttempts.get(sessionID) ?? 0) + 1
        errorAttempts.set(sessionID, attempt)
        const delay = Math.min(60000, 3000 * Math.pow(2, Math.min(attempt - 1, 5)))
        const reason =
          name === "MessageOutputLengthError"
            ? "previous output was truncated — continue in smaller chunks"
            : name === "ContextOverflowError"
              ? "context overflow — continue after compaction with minimal reads"
              : `provider error ${status ?? name} — retrying (attempt ${attempt})`
        scheduleContinue(sessionID, delay, reason)
      }
    },

    "experimental.compaction.autocontinue": async (input, output) => {
      const state = readState(stateDir)
      if (state && state.status === "active" && state.sessionID === input.sessionID) {
        output.enabled = true
      }
    },

    "experimental.session.compacting": async (_input, output) => {
      const state = readState(stateDir)
      if (!state) return
      output.context.push(
        `Autopilot state lives in ${STATE_DIR}/${STATE_FILE}. goal="${state.goal}"; status=${state.status}; iteration=${state.iteration}/${state.maxIterations}; nextStep=${state.nextStep ?? "none"}. Preserve the goal, the next step, and the instruction to keep checkpointing after compaction.`,
      )
    },
  }
}

export default DeepSeekAutopilot
