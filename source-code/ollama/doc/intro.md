# Introduction to ollama_api

This library provides a Clojure interface for interacting with the Ollama REST API. Ollama allows you to run large language models (LLMs) like Mistral, Llama, and Qwen locally on your hardware without requiring API keys.

## Features

- Simple API for text completions and chat conversations
- Support for streaming responses
- Input validation using clojure.spec
- Configurable base URL and default model
- Comprehensive error handling

## Usage

```clojure
(require '[ollama-api.core :as ollama])

;; Simple completion
(ollama/completions "Hello, world!")

;; Chat conversation
(ollama/chat [{:role "user" :content "Hello!"}])

;; With custom options
(ollama/completions "Write a poem" {:model "llama2" :temperature 0.8})

;; Streaming
(ollama/completions-stream "Tell me a story" (fn [chunk] (println chunk)))
```

See the README.md for more detailed documentation.