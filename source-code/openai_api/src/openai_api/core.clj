(ns openai-api.core
  (:require [clj-http.client :as client]
            [clojure.data.json :as json]))

(def model2 "gpt-5.4-nano")
(def embedding-model "text-embedding-3-small")

(def api-key (System/getenv "OPENAI_API_KEY"))

(def base-url "https://api.openai.com/v1")

(defn- post-json
  "POST BODY (a Clojure map) to the OpenAI ENDPOINT and return the parsed
   JSON response. Throws ExceptionInfo when the API key is missing or the
   API returns a non-2xx status."
  [endpoint body]
  (when (empty? api-key)
    (throw (ex-info "OPENAI_API_KEY environment variable not set" {})))
  (let [response (client/post (str base-url endpoint)
                              {:headers {"Authorization" (str "Bearer " api-key)
                                         "Content-Type"  "application/json"}
                               :body (json/write-str body)
                               :socket-timeout 60000
                               :connection-timeout 10000
                               :throw-exceptions false})]
    (if (client/success? response)
      (json/read-str (:body response) :key-fn keyword)
      (throw (ex-info (str "OpenAI API error: HTTP " (:status response))
                      {:status (:status response)
                       :body   (:body response)})))))

(defn completions [prompt]
  (-> (post-json "/chat/completions"
                 {:model model2
                  :messages [{:role "user" :content prompt}]})
      :choices first :message :content))

;; (completions "what is 1 + 14?")

(defn summarize [text]
  (completions (str "Summarize the following text:\n\n" text)))

(defn answer-question
  "Use the OpenAI API for question answering"
  [text]
  (completions (str "Answer the following question:\n\n" text)))

(defn embeddings
  "Return the embedding vector for TEXT. Throws ExceptionInfo on API errors.
   OpenAI embeddings are normalized to unit length, so dot-product is
   equivalent to cosine similarity."
  [text]
  (let [embedding (-> (post-json "/embeddings"
                                 {:input text
                                  :model embedding-model})
                      :data first :embedding)]
    (when-not (seq embedding)
      (throw (ex-info "OpenAI API returned no embedding" {:text text})))
    embedding))

(defn dot-product [a b]
  (reduce + (map * a b)))
