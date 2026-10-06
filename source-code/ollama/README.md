# Running LLMs Locally Using Ollama — Example for "Practical Artificial Intelligence Programming With Clojure"

> **Book Chapter:** [Running LLMs Locally Using Ollama](https://leanpub.com/read/clojureai/leanpub-auto-running-llms-locally-using-ollama) — free to read online.

This example shows how to call the [Ollama](https://ollama.ai) REST API from Clojure using `clj-http`. Ollama lets you run open-weight LLMs (Mistral, Llama, Qwen, etc.) entirely on your own hardware with no API key required. The library provides a simple `completions` function that sends a prompt and returns the model's response.

## Prerequisites

| Tool | Version |
|------|---------|
| Java | 11+ |
| [Leiningen](https://leiningen.org) | 2.9+ |
| [Ollama](https://ollama.ai) | Latest |

Install and pull a model (cached after first download):

    ollama pull mistral
    ollama pull llama3.2:3b

## Usage

To run examples:

```
clj -M:example
```

Otherwise, to use as a library:

### Basic Completions

```clojure
(require '[ollama-api.core :as ollama])

;; Simple text completion
(ollama/completions "Explain quantum computing in simple terms")

;; With options
(ollama/completions "Write a poem about Clojure" 
  {:model "llama2" :temperature 0.8})
```

### Chat Conversations

```clojure
;; Chat with a model
(def messages [{:role "user" :content "Hello, how are you?"}
               {:role "assistant" :content "I'm doing well, thanks!"}
               {:role "user" :content "Can you help me with Clojure?"}])

(ollama/chat messages)

;; With streaming
(defn print-chunk [chunk]
  (print (chunk :response))
  (flush))

(ollama/chat-stream messages 
  (fn [response] 
    (println "Got chunk:" response)))
```

### Convenience Functions

```clojure
;; Summarize text
(ollama/summarize "Your long text to summarize here...")

;; Ask questions
(ollama/answer-question "What is the capital of France?")

;; With custom model
(ollama/set-model! "llama2")
(ollama/completions "Hello, world!")

;; Custom base URL (for different Ollama deployments)
(ollama/set-base-url! "http://your-ollama-server:11434")
```

### Streaming Completions

```clojure
;; Stream completions with a callback
(ollama/completions-stream 
  "Write a story about AI" 
  (fn [chunk] 
    (print (get-in chunk [:response]))
    (flush)))

;; Configure from environment
(ollama/configure-from-env) ; Uses OLLAMA_URL env var
```

## Configuration

The library supports dynamic configuration via:

- `*base-url*` - The Ollama server URL (default: `"http://localhost:11434"`)
- `*default-model*` - Default model to use (default: `"mistral:v0.3"`)

### Environment Variables

You can configure the Ollama URL via the `OLLAMA_URL` environment variable:

```bash
export OLLAMA_URL="http://your-ollama-server:11434"
```

## Run

Start the Ollama server in one terminal:

    ollama serve

Run the tests in another terminal:

    lein test

Or with deps.edn:

    clojure -M:test

### Run the Example

To run the example script that demonstrates the library with `llama3.2:3b`:

    lein run

Or with deps.edn:

    clojure -M -m examples.example

Note: Make sure you have the model pulled locally:

    ollama pull llama3.2:3b

## Architecture

![Generated image](architecture.png)

## API Reference

### Functions

| Function | Description |
|----------|-------------|
| `completions` | Text completion with optional model and settings |
| `completions-stream` | Streaming text completion with callback |
| `chat` | Chat conversation with messages |
| `chat-stream` | Streaming chat with callback |
| `summarize` | Summarize text |
| `answer-question` | Question answering |
| `set-model!` | Set default model |
| `set-base-url!` | Set Ollama server URL |
| `configure-from-env` | Load config from environment variables |

### Error Handling

All functions throw `ExceptionInfo` with useful context on errors:

```clojure
(try
  (ollama/completions "test")
  (catch Exception e
    (println "Error:" (ex-data e))))
```

## Book and License

Book URI: https://leanpub.com/clojureai — you can read the book for free online at https://leanpub.com/clojureai/read

Copyright © 2021-2026 Mark Watson. All rights reserved.

This program and the accompanying materials are made available under the
terms of the Eclipse Public License 2.0 which is available at
http://www.eclipse.org/legal/epl-2.0.