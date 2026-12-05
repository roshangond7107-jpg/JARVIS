import { getSkillForIntent } from "./skills.mjs";

const INTENTS = [
  { name: "research", pattern: /\b(research|search|look up|find online|latest|current|compare sources|verify|sources|news|today|google)\b|\b(jaanch|taza|khabar|dhundo|khojo|internet pe|online dhoondo)\b/i },
  { name: "explain", pattern: /\b(explain|teach|why|how does|meaning|define|samjha|batao|kyun|kaise)\b/i },
  { name: "planning", pattern: /\b(plan|schedule|roadmap|organize|prioriti[sz]e|routine|timetable)\b|\b(plan banao|routine banao|time table banao)\b/i },
  { name: "device_action", pattern: /\b(open app|turn on|turn off|set (an )?alarm|call|send message|change setting)\b|\b(app kholo|alarm lagao|band karo|chalu karo|message bhejo|call karo)\b/i }
];

export function classifyIntent(payload) {
  if (payload.conversationMode === "RESEARCH" || payload.webSearch) return "research";
  const text = payload.message.trim();
  return INTENTS.find((intent) => intent.pattern.test(text))?.name ?? "conversation";
}

export function createBrainPlan(payload) {
  const intent = classifyIntent(payload);
  const skill = getSkillForIntent(intent);
  const safeguards = [
    "JARVIS Core Brain: first understand intent, then select the appropriate skill and response strategy.",
    "Use conversation history to resolve references and avoid asking for information already provided.",
    "Do not claim an action, tool call, search, memory write, or device change unless the corresponding capability actually ran successfully.",
    "For device actions, explain the proposed action and require explicit user confirmation before any consequential change. The Android action adapter is currently unavailable; never imply that an action was executed.",
    "Keep private credentials and secrets out of replies, logs, memory, and model prompts."
  ];
  const strategies = {
    research: "Research strategy: gather relevant evidence from available search tools, compare independent reliable sources, separate confirmed facts from uncertainty, and give source links. If search is unavailable, disclose that clearly.",
    explain: "Teaching strategy: identify the user's likely knowledge level, explain the core idea in logical steps, define unfamiliar terms, then use a simple example.",
    planning: "Planning strategy: turn the goal into ordered, realistic steps, identify dependencies and blockers, and distinguish completed work from proposed work.",
    device_action: "Device-action strategy: treat this as a requested action, not permission to execute it. Check available capabilities and ask confirmation before consequential actions.",
    conversation: "Conversation strategy: answer the actual intent directly, preserve context, and keep the exchange natural."
  };
  return {
    intent,
    skill,
    instructions: [...safeguards, strategies[intent]].join("\n\n")
  };
}
