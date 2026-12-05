/**
 * JARVIS skill registry.
 *
 * This registry describes capabilities and their permission requirements. It does
 * not execute Android actions; adapters must be implemented and permission-gated
 * before any skill can be marked executable.
 */
export const SKILLS = Object.freeze({
  conversation: Object.freeze({
    id: "conversation",
    description: "Answer general questions and continue contextual conversation.",
    execution: "model",
    permissions: [],
    requiresConfirmation: false,
    available: true
  }),
  research: Object.freeze({
    id: "research",
    description: "Research a topic, compare available sources, and return citations.",
    execution: "model_with_web_search",
    permissions: ["web_search"],
    requiresConfirmation: false,
    available: true
  }),
  explain: Object.freeze({
    id: "explain",
    description: "Teach a concept step by step at the user's level.",
    execution: "model",
    permissions: [],
    requiresConfirmation: false,
    available: true
  }),
  planning: Object.freeze({
    id: "planning",
    description: "Create plans, schedules, and ordered task breakdowns.",
    execution: "model",
    permissions: [],
    requiresConfirmation: false,
    available: true
  }),
  android_action: Object.freeze({
    id: "android_action",
    description: "Request an Android device action through a future allowlisted adapter.",
    execution: "android_adapter_not_connected",
    permissions: ["android_action"],
    requiresConfirmation: true,
    available: false
  })
});

export function getSkillForIntent(intent) {
  const skillId = ({
    conversation: "conversation",
    research: "research",
    explain: "explain",
    planning: "planning",
    device_action: "android_action"
  })[intent] ?? "conversation";
  return SKILLS[skillId];
}
