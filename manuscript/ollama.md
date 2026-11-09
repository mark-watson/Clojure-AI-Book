# Running LLMs Locally Using Ollama

In the last two chapters we used cloud services to run LLMs. For my personal research and experimentation I prefer running smaller models locally on my Mac Mini that has 32G of memory. We will use the Ollama system that runs on macOS, Linux, and Windows. Here we use the Llama 3.2 3B LLM (`llama3.2:3b`). If you prefer another model, you can substitute its name (such as `mistral` or `qwen3:0.6b`) using `set-model!` or the `:model` option.

You need to install Ollama on your system: https://ollama.ai

You then need to install the `llama3.2:3b` model (this takes a while the first time, but the model file is cached so future startups are fast):

**ollama run llama3.2:3b**


## Running the Example Tests

Before we look at the code, you might want to run the example tests first:

In one console, run the Ollama REST API service:

**ollama serve**

Then run the tests in another console:

**lein test**

{width: "80%"}
![Architecture for Ollama example](FIG_ollama.jpg)

## Clojure Client Library for the Ollama Service REST APIs

The following Clojure code (**ollama/src/ollama_api/core.clj**) defines a client library for interacting with the Ollama REST API text generation and chat services. It includes `clojure.spec.alpha` input validation, synchronous and streaming completions and chat, and helper functions:

Dependencies:

- `(:require [clj-http.client :as client])` for HTTP requests.
- `(:require [clojure.data.json :as json])` for JSON processing.
- `(:require [clojure.spec.alpha :as s])` for validating prompts and chat message maps.

**ollama-helper** is a private function (indicated by `-` prefix) that makes a POST request to the configured Ollama endpoint (`/api/generate` or `/api/chat`), checks for a successful status, and parses the JSON response into a keywordized Clojure map.

The **completions** and **chat** functions validate their inputs, merge any caller options with `*default-model*` (`"llama3.2:3b"`), and call **ollama-helper**. Streaming variants (**completions-stream** and **chat-stream**) accept an `on-chunk` callback.

The **summarize** and **answer-question** functions wrap **completions** with task-specific prompt prefixes.


```clojure
(ns ollama-api.core
  (:require [clj-http.client :as client]
            [clojure.data.json :as json]
            [clojure.spec.alpha :as s]))

;; Dynamic vars for configuration
(def ^:dynamic *base-url* "http://localhost:11434")
(def ^:dynamic *default-model* "llama3.2:3b")

;; Spec definitions for validation
(s/def ::role #(or (#{:user :assistant :system} %)
                   (and (string? %) (#{"user" "assistant" "system"} %))))
(s/def ::content string?)
(s/def ::message (s/keys :req-un [::role ::content]))
(s/def ::messages (s/coll-of ::message :gen-gen-validator true))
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

(defn completions
  "Use the Ollama API for text completions.
   Options can include :model, :stream, etc.
   Throws ExceptionInfo on validation or API errors."
  ([prompt-text]
   (completions prompt-text {}))
  ([prompt-text opts]
   (validate-prompt prompt-text)
   (let [body (merge {:model *default-model*
                      :prompt prompt-text
                      :stream false}
                     opts)
         result (ollama-helper "/api/generate" body)]
     (:response result))))

(defn chat
  "Use the Ollama API for chat conversations.
   Messages should be a collection of maps like {:role \"user\" :content \"Hello\"}."
  ([messages]
   (chat messages {}))
  ([messages opts]
   (validate-messages messages)
   (let [body (merge {:model *default-model*
                      :messages messages
                      :stream false}
                     opts)
         result (ollama-helper "/api/chat" body)]
     (get-in result [:message :content]))))

(defn summarize
  "Use the Ollama API for text summarization"
  [prompt-text]
  (completions (str "Summarize the following text: " prompt-text)))

(defn answer-question
  "Use the Ollama API for question answering"
  [prompt-text]
  (completions (str "Answer the following question: " prompt-text)))
```


Here is a representative excerpt of the unit tests in **ollama/test/ollama_api/core_test.clj**, which use `with-redefs` to test the client deterministically and also validate error handling and `clojure.spec` checks:

```clojure
(ns ollama-api.core-test
  (:require [clojure.test :refer :all]
            [ollama-api.core :as ollama]))

(def some-text
  "Jupiter is the fifth planet from the Sun and the largest in the Solar System. It is a gas giant with a mass one-thousandth that of the Sun, but two-and-a-half times that of all the other planets in the Solar System combined. Jupiter is one of the brightest objects visible to the naked eye in the night sky, and has been known to ancient civilizations since before recorded history. It is named after the Roman god Jupiter.[19] When viewed from Earth, Jupiter can be bright enough for its reflected light to cast visible shadows,[20] and is on average the third-brightest natural object in the night sky after the Moon and Venus.")

(deftest completions-test
  (testing "ollama completions API with mocked HTTP"
    (with-redefs [clj-http.client/post (fn [_ _]
                                        {:status 200
                                         :body "{\"response\": \"Mocked completions result\"}"})]
      (let [results (ollama/completions "He walked to the river")]
        (is (string? results))
        (is (= "Mocked completions result" results))))))

(deftest summarize-test
  (testing "ollama summarize API with mocked HTTP"
    (with-redefs [clj-http.client/post (fn [_ _]
                                        {:status 200
                                         :body "{\"response\": \"Mocked summary\"}"})]
      (let [results (ollama/summarize some-text)]
        (is (= "Mocked summary" results))))))

(deftest question-answering-test
  (testing "ollama question-answering API with mocked HTTP"
    (with-redefs [clj-http.client/post (fn [_ _]
                                        {:status 200
                                         :body "{\"response\": \"Mocked answer\"}"})]
      (let [results (ollama/answer-question "Where is the Valley of Kings?")]
        (is (= "Mocked answer" results))))))

(deftest chat-test
  (testing "ollama chat API with mocked HTTP"
    (with-redefs [clj-http.client/post (fn [_ _]
                                        {:status 200
                                         :body "{\"message\": {\"content\": \"Mocked chat response\"}}"})]
      (let [messages [{:role "user" :content "Hello, who are you?"}]
            results (ollama/chat messages)]
        (is (= "Mocked chat response" results))))))
```

The output will change each time you run the tests. The output from Large Language Models (LLMs) usually change each time you run the same tests or prompts. This variability stems from several key factors:

- Stochasticity: LLMs are complex neural networks trained on massive datasets. During training these networks develop internal representations and probabilistic weights that influence their outputs. When generating text LLMs sample from these weights, introducing an inherent element of randomness. This means even with identical inputs and identical LLM weights the same prompt used repeatedly can lead to slightly different outputs.
- Temperature: Some LLMs use a temperature parameter to control the "randomness" of their outputs. A higher temperature encourages exploration of less likely but potentially more creative responses, while a lower temperature leads to more deterministic and consistent outputs.
- Beam Search vs. Sampling: Different decoding strategies can also impact output variability. Beam search focuses on the most likely sequences, gradually refining them, while sampling explores a wider range of possibilities. Beam search typically leads to less variation compared to sampling, but even within beam search, there can be randomness in how ties are broken when choosing the next word.

I edited the following output shortening the output from the text completion test and by adding labels for each test:

 ```console
 $ lein test

COMPLETION TEST:

lein test ollama-api.core-test
He walked to the river, feeling the cool breeze on his skin and the gentle rustling of leaves in the trees. The sun was just beginning to set, casting a warm orange glow across the sky. As he approached the water's edge, he could see the ripples created by the gentle flow of the river. He stopped for a moment to take it all in, feeling a sense of peace and tranquility wash over him.

As he continued on his journey, he couldn't help but think about how much the world had changed in recent times. The pandemic had brought with it so much uncertainty and fear, but now, as he stood by the river, he felt grateful to be alive and able to enjoy such simple pleasures. He made a mental note to come back here more often, to take time for himself and to appreciate the beauty of nature....

SUMMARIZATION TEST:

Jupiter is a massive gas giant planet located in our solar system. It's the fifth planet from the sun and is known for being one of the brightest objects visible to the naked eye at night. With a mass one-thousandth that of the sun, it has a unique place in the cosmos.

QUESTION ANSWERING TEST:

The Valley of Kings is located in Egypt, specifically in the region of Giza. It is a valley on the west bank of the Nile River and is known for its abundance of royal tombs dating back to ancient Egypt's New Kingdom period.
 ```

## Optional Practice Problems

1. **Model Switching**: Connect `source-code/ollama` to a different lightweight model (e.g., `phi3` or `gemma2:2b`) and print responses to a series of prompts.
2. **Token Streaming**: Implement a streaming response handler so that generated tokens are printed to the stdout console in real time.
3. **Stop Sequence Config**: Customize model parameters such as stop sequences in the request body to force early response termination.
