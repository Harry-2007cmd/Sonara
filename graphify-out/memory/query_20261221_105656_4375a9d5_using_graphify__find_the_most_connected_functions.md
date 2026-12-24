---
type: "query"
date: "2026-12-21T10:56:56.611744+00:00"
question: "Using Graphify, find the most connected functions in Sonara. What would break if I changed one? Show the callers and tests."
contributor: "graphify"
outcome: "useful"
source_nodes: [".publish()", ".persistQueue()", ".rank()", ".embeddingOf()"]
---

# Q: Using Graphify, find the most connected functions in Sonara. What would break if I changed one? Show the callers and tests.

## Answer

Expanded from original query via graph vocabulary: [publish, persistqueue, rank, embeddingof, callers, tests]. God-node ranking: publish() and rank() are the most connected non-composable functions (degree 19 each); persistQueue() degree 13, StyleClassifier.embeddingOf() degree 9. publish() callers: playSongs, shufflePlay, addToQueue, playNext, removeFromQueue, moveQueueItem, clearQueue, togglePlayPause, play, pause, skipNext, skipPrevious, seekTo, reportCurrentUnplayable, restoreQueue, updateTicker; callback call sites at lines 60/74/81/88; tests: none. persistQueue callers: playSongs, shufflePlay, addToQueue, playNext, removeFromQueue, moveQueueItem, clearQueue, seekTo, reportCurrentUnplayable; callback call sites at 61/82/89; tests: none. rank callers: HomeViewModel and 3 OnDeviceRecommenderTest tests; tests: OnDeviceRecommenderTest lines 48/62/69. StyleClassifier.embeddingOf callers: predict, rank, recommender private embeddingOf, test embedding is deterministic; tests: StyleClassifierTest line 48.

## Outcome

- Signal: useful

## Source Nodes

- .publish()
- .persistQueue()
- .rank()
- .embeddingOf()