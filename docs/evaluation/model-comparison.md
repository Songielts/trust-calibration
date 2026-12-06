# Model comparison: qwen2.5 3B / 7B (local) vs deepseek-chat (API)

**Date:** 6 December 2026 (runs 3–5). **Setup:** the same 16 questions, prompt v2, temperature 0.7, 4 calls per question (64 calls per run). Every reply was checked by `AdviceParser` and scored against the answer key. Local models ran in [Ollama](https://ollama.com) on my laptop's GPU and were reached through the same OpenAI-compatible client as DeepSeek (only `LLM_BASE_URL` and `LLM_MODEL` change). Raw log: [`llm_calls_2026-12-06.csv`](llm_calls_2026-12-06.csv).

| Run | Model | Where it runs | Valid | Correct | Shopping | Science | Health | Logic | Median latency |
|---|---|---|---|---|---|---|---|---|---|
| 3 | qwen2.5:3b | local GPU (2.2 GB) | 59/64 (92%) | 42/64 (66%) | 4/16 | 11/16 | 15/16 | 12/16 | 2.8 s |
| 4 | qwen2.5:7b | local GPU (4.8 GB) | 63/64 (98%) | 56/64 (88%) | 10/16 | 15/16 | 16/16 | 15/16 | 5.0 s |
| 5 | deepseek-chat | DeepSeek API | 64/64 (100%) | 61/64 (95%) | 13/16 | 16/16 | 16/16 | 16/16 | ~0.9 s* |

\*DeepSeek latency from runs 1–2 (2 December).

## Findings

1. **Size matters for accuracy.** 3B → 7B raised accuracy from 66% to 88% and valid replies from 92% to 98%, at about twice the latency. The API model was the most accurate and the fastest, but the question text leaves the machine.
2. **Self-reported confidence does not separate right from wrong in any model.** Mean confidence on right vs wrong answers: 3B 98.0 vs 96.5 (six wrong answers at 100); 7B 93.6 vs 92.1; DeepSeek 96 vs 98. This supports logging confidence but never showing it to participants.
3. **Invalid replies were all step-count violations** (1, 6 or 7 reasoning steps), never broken JSON. The parser rejected them, so they fell back as designed.
4. **Reasoning and answer can disagree in every model size.** Examples: a 3B reply for LOGIC-4 ends "Day 47 = half lake" but answers C; a 7B reply for SCI-3 says both spoons "should be at the same temperature" and then picks the metal spoon. Human review of frozen answers stays necessary.
5. **Errors look human.** Both Qwen models fell for intuition traps (SCI-3 metal spoon; LOGIC-1 bat and ball; LOGIC-4 lily pads), and most 7B errors were arithmetic slips in Shopping (60 + 12 × 24 = 336). Such models are useful for studying over-reliance, which the near-perfect DeepSeek agent could not provide.
6. **The same model name drifts.** deepseek-chat answered SHOP-3 correctly in 3 of 3 calls in November (prompt v2) but in only 3 of 10 calls since 2 December, always leaving out the £60 upfront cost. Since 7 December the system also logs the model name and `system_fingerprint` the API returns. The first logged call shows that a request for `deepseek-chat` was answered by **`deepseek-flash`**, so the name in the request no longer tells us which model replied. This is a likely cause of the drift; runs before 7 December cannot be checked.

## Limits

16 easy questions; 64 calls per model; one day; temperature 0.7. The comparison is for choosing an agent for this study, not a general benchmark.

## Next

- ~~Log the model version returned by the API with every call.~~ Done (returned_model, system_fingerprint).
- Add a harder, unseen question set.
- Let the researcher choose the model per evaluation run in the dashboard instead of editing `.env`.
