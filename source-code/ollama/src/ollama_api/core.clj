(ns ollama-api.core
  (:require [clj-http.client :as client]
            [clojure.data.json :as json]
            [clojure.java.io :as io]
            [clojure.spec.alpha :as s]
            [clojure.string :as str]))

;; Dynamic vars for configuration
(def ^:dynamic *base-url* "http://localhost:11434")
(def ^:dynamic *default-model* "llama3.2:3b")

;; Spec definitions for validation
(s/def ::role #(or (#{:user :assistant :system} %)
                   (and (string? %) (#{"user" "assistant" "system"} %))))
(s/def ::content string?)
(s/def ::message (s/keys :req-un [::role ::content]))
(s/def ::messages (s/coll-of ::message))
(s/def ::model string?)
(s/def ::prompt string?)
(s/def ::stream boolean?)
(s/def ::opts (s/keys :opt-un [::model ::stream]))

;; Helper functions for spec validation
(defn validate-prompt [prompt]
  (when (or (nil? prompt) (not (string? prompt)))
    (throw (ex-info "Invalid prompt: must be a non-nil string"
                    {:prompt prompt})))
  true)

(defn validate-messages [messages]
  (when (or (nil? messages) (not (sequential? messages)))
    (throw (ex-info "Invalid messages: must be a collection"
                    {:messages messages})))
  (when-not (s/valid? ::messages messages)
    (throw (ex-info "Invalid messages format"
                    {:messages messages
                     :explain (s/explain-data ::messages messages)})))
  true)

(defn- ollama-helper [endpoint body]
  (let [response (client/post
                  (str *base-url* endpoint)
                  {:accept :json
                   :headers {"Content-Type" "application/json"}
                   :body (json/write-str body)
                   :throw-exceptions false})]
    (if (client/success? response)
      (json/read-str (:body response) :key-fn keyword)
      (throw (ex-info "Ollama API error"
                      {:status (:status response)
                       :body (:body response)})))))

(defn- body-reader
  "Return a BufferedReader over an HTTP response body, which is an
   InputStream when requested with :as :stream (or a String in tests)."
  ^java.io.BufferedReader [body]
  (if (string? body)
    (java.io.BufferedReader. (java.io.StringReader. body))
    (io/reader body)))

(defn- ollama-helper-stream
  "Helper for streaming responses from the Ollama API.
   Ollama streams newline-delimited JSON objects. Each object is parsed as it
   arrives, CHUNK-TEXT extracts its text fragment, and ON-CHUNK is called with
   that fragment. Stops at the object with \"done\": true.
   Returns the full concatenated response text."
  [endpoint body chunk-text on-chunk]
  (let [response (client/post
                  (str *base-url* endpoint)
                  {:headers {"Content-Type" "application/json"}
                   :body (json/write-str body)
                   :as :stream
                   :throw-exceptions false})]
    (if-not (client/success? response)
      (throw (ex-info "Ollama API error"
                      {:status (:status response)
                       :body (let [b (:body response)]
                               (if (string? b) b (some-> b slurp)))}))
      (with-open [rdr (body-reader (:body response))]
        (let [sb (StringBuilder.)]
          (loop []
            (when-let [line (.readLine rdr)]
              (if (str/blank? line)
                (recur)
                (let [chunk (json/read-str line :key-fn keyword)]
                  (when-let [err (:error chunk)]
                    (throw (ex-info "Ollama API error" {:error err})))
                  (when-let [text (not-empty (chunk-text chunk))]
                    (.append sb ^String text)
                    (on-chunk text))
                  (when-not (:done chunk)
                    (recur))))))
          (str sb))))))

(defn completions
  "Use the Ollama API for text completions.
   Options can include :model, :stream, etc.
   Throws ExceptionInfo on validation or API errors."
  ([prompt-text]
   (completions prompt-text {}))
  ([prompt-text opts]
   (validate-prompt prompt-text)
   (try
     (let [body (merge {:model *default-model*
                        :prompt prompt-text
                        :stream false}
                       opts)
           result (ollama-helper "/api/generate" body)]
       (if (contains? result :response)
         (:response result)
         (throw (ex-info "Unexpected response format from Ollama API"
                         {:result result}))))
     (catch clojure.lang.ExceptionInfo e
       (throw e))
     (catch Exception e
       (throw (ex-info "Failed to generate completions"
                       {:prompt-text prompt-text
                        :opts opts}
                       e))))))

(defn completions-stream
  "Use the Ollama API for streaming text completions.
   Calls (on-chunk text-fragment) as each piece of the response arrives and
   returns the full response text. Options can include :model, etc."
  ([prompt-text on-chunk]
   (completions-stream prompt-text {} on-chunk))
  ([prompt-text opts on-chunk]
   (validate-prompt prompt-text)
   (try
     (let [body (merge {:model *default-model*
                        :prompt prompt-text
                        :stream true}
                       opts)]
       (ollama-helper-stream "/api/generate" body :response on-chunk))
     (catch clojure.lang.ExceptionInfo e
       (throw e))
     (catch Exception e
       (throw (ex-info "Failed to stream completions"
                       {:prompt-text prompt-text
                        :opts opts}
                       e))))))

(defn chat
  "Use the Ollama API for chat conversations.
   Messages should be a collection of maps like {:role \"user\" :content \"Hello\"}.
   Options can include :model, :stream, etc.
   Throws ExceptionInfo on validation or API errors."
  ([messages]
   (chat messages {}))
  ([messages opts]
   (validate-messages messages)
   (try
     (let [body (merge {:model *default-model*
                        :messages messages
                        :stream false}
                       opts)
           result (ollama-helper "/api/chat" body)]
       (if-let [content (get-in result [:message :content])]
         content
         (throw (ex-info "Unexpected response format from Ollama API"
                         {:result result}))))
     (catch clojure.lang.ExceptionInfo e
       (throw e))
     (catch Exception e
       (throw (ex-info "Failed to chat"
                       {:messages messages
                        :opts opts}
                       e))))))

(defn chat-stream
  "Use the Ollama API for streaming chat responses.
   Calls (on-chunk text-fragment) as each piece of the response arrives and
   returns the full response text.
   Messages should be a collection of maps like {:role \"user\" :content \"Hello\"}.
   Options can include :model, etc."
  ([messages on-chunk]
   (chat-stream messages {} on-chunk))
  ([messages opts on-chunk]
   (validate-messages messages)
   (try
     (let [body (merge {:model *default-model*
                        :messages messages
                        :stream true}
                       opts)]
       (ollama-helper-stream "/api/chat" body #(get-in % [:message :content]) on-chunk))
     (catch clojure.lang.ExceptionInfo e
       (throw e))
     (catch Exception e
       (throw (ex-info "Failed to stream chat"
                       {:messages messages
                        :opts opts}
                       e))))))

(defn summarize
  "Use the Ollama API for text summarization"
  [prompt-text]
  (completions (str "Summarize the following text: " prompt-text)))

(defn answer-question
  "Use the Ollama API for question answering"
  [prompt-text]
  (completions (str "Answer the following question: " prompt-text)))

;; Utility function to set configuration from environment
(defn configure-from-env
  "Configure *base-url* from environment variable OLLAMA_URL"
  []
  (let [url (System/getenv "OLLAMA_URL")]
    (when url
      (alter-var-root #'*base-url* (constantly url)))))

;; Convenience function to set model
(defn set-model!
  "Set the default model to use for API calls"
  [model-name]
  (alter-var-root #'*default-model* (constantly model-name)))

;; Convenience function to set base URL
(defn set-base-url!
  "Set the base URL for the Ollama API"
  [url]
  (alter-var-root #'*base-url* (constantly url)))