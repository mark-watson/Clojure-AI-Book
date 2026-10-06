;; Example usage of the Ollama API library with llama3.2:3b model
;; Run with: lein run -m examples.example
;; Or with deps.edn: clojure -M examples/example.clj

(ns examples.example
  (:require [ollama-api.core :as ollama]))

(defn -main []
  ;; Set up with llama3.2:3b model
  (ollama/set-model! "llama3.2:3b")
  (println "Using model:" ollama/*default-model*)
  (println)
  
  ;; Example 1: Simple completion
  (println "=== Example 1: Simple Completion ===")
  (println "Prompt: 'Explain quantum computing in simple terms'")
  (try
    (let [result (ollama/completions "Explain quantum computing in simple terms")]
      (println "Response:" result)
      (println))
    (catch Exception e
      (println "Error:" (ex-message e))))
  
  ;; Example 2: Chat
  (println "=== Example 2: Chat ===")
  (println "Messages: [{:role \"user\" :content \"Hello! What can you help me with?\"}]")
  (try
    (let [messages [{:role "user" :content "Hello! What can you help me with?"}]
          result (ollama/chat messages)]
      (println "Response:" result)
      (println))
    (catch Exception e
      (println "Error:" (ex-message e))))
  
  ;; Example 3: Question answering
  (println "=== Example 3: Question Answering ===")
  (println "Question: 'What is the capital of France?'")
  (try
    (let [result (ollama/answer-question "What is the capital of France?")]
      (println "Answer:" result)
      (println))
    (catch Exception e
      (println "Error:" (ex-message e))))
  
  ;; Example 4: Summarization
  (println "=== Example 4: Summarization ===")
  (println "Text: 'Artificial intelligence is transforming...'")
  (try
    (let [long-text "Artificial intelligence is transforming the way we live and work. From virtual assistants to self-driving cars, AI applications are becoming increasingly common in our daily lives. Machine learning algorithms can now understand natural language, recognize images, and make predictions based on data patterns."
          result (ollama/summarize long-text)]
      (println "Summary:" result)
      (println))
    (catch Exception e
      (println "Error:" (ex-message e))))
  
  ;; Example 5: Chat with options
  (println "=== Example 5: Chat with Custom Options ===")
  (try
    (let [messages [{:role "user" :content "Write a short poem about Clojure programming"}]
          result (ollama/chat messages {:temperature 0.7 :top_k 40})]
      (println "Response:" result))
    (catch Exception e
      (println "Error:" (ex-message e))))
  
  (println)
  (println "Examples complete!"))