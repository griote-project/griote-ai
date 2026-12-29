// Load test of the answer stream (dossier, open question: volume at launch). k6 is AGPL, run in
// its container, against a backend whose model is a local one or the offline gateway:
//   docker run --rm -i --network host -e TOKEN=$(scripts/dev-token.sh k6) grafana/k6 run - < ops/k6/answers.js
// Each virtual user opens a conversation and asks; the check is the time to the first event and
// to the end, per the indicators of section 12.
import http from "k6/http"
import { check } from "k6"
import { Trend } from "k6/metrics"

const BASE = __ENV.BASE_URL || "http://localhost:8081"
const HEADERS = { Authorization: `Bearer ${__ENV.TOKEN}`, "Content-Type": "application/json" }
const answer = new Trend("griote_answer_duration", true)

export const options = {
  scenarios: {
    ramp: { executor: "ramping-vus", startVUs: 1, stages: [{ duration: "30s", target: 20 }, { duration: "1m", target: 50 }, { duration: "30s", target: 0 }] },
  },
  thresholds: {
    http_req_failed: ["rate<0.01"],
    griote_answer_duration: ["p(95)<30000"],
  },
}

const QUESTIONS = [
  "Qu'est-ce qu'un réseau de neurones convolutif ?",
  "Quels travaux existent sur la détection de fraude au mobile money ?",
  "Comment évaluer un modèle de classification déséquilibré ?",
]

export default function () {
  const conversation = http.post(`${BASE}/api/v1/conversations`, "{}", { headers: HEADERS })
  check(conversation, { "conversation created": (r) => r.status === 201 })
  if (conversation.status !== 201) return
  const id = conversation.json("id")
  const started = Date.now()
  const reply = http.post(
    `${BASE}/api/v1/conversations/${id}/messages`,
    JSON.stringify({ content: QUESTIONS[__ITER % QUESTIONS.length] }),
    { headers: { ...HEADERS, Accept: "text/event-stream" }, timeout: "120s" },
  )
  answer.add(Date.now() - started)
  check(reply, {
    "stream opened": (r) => r.status === 200,
    "stream finished": (r) => /event:(done|refused)/.test(r.body),
  })
}
