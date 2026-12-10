(ns moonshot-api.core
  (:require [clj-http.client :as client]
            [clojure.data.json :as json])
  (:gen-class))

;; Define the API key, base URL, and model for Moonshot AI
(def moonshot-api-key (System/getenv "MOONSHOT_API_KEY"))
(def moonshot-base-url "https://api.moonshot.ai/v1")
(def moonshot-model "kimi-k2-0711-preview")

(defn- post-chat
  "POST BODY to the Moonshot chat completions endpoint and return the first
   choice of the parsed response. Throws ExceptionInfo when the API key is
   missing or the API returns a non-2xx status."
  [body]
  (when (empty? moonshot-api-key)
    (throw (ex-info "MOONSHOT_API_KEY environment variable not set" {})))
  (let [response (client/post (str moonshot-base-url "/chat/completions")
                              {:headers {"Authorization" (str "Bearer " moonshot-api-key)
                                         "Content-Type"  "application/json"}
                               :body    (json/write-str body)
                               :socket-timeout 120000
                               :connection-timeout 10000
                               :throw-exceptions false})]
    (if (client/success? response)
      (-> (json/read-str (:body response) :key-fn keyword) :choices first)
      (throw (ex-info (str "Moonshot API error: HTTP " (:status response))
                      {:status (:status response)
                       :body   (:body response)})))))

(defn completions
  "Sends a prompt to the Moonshot AI chat completions API and returns the
   reply text. Throws ExceptionInfo on errors."
  [prompt]
  (-> (post-chat {:model moonshot-model
                  :messages [{:role "system" :content "You are Kimi, an AI assistant provided by Moonshot AI. You are proficient in English conversations. You provide users with safe, helpful, and accurate answers."}
                             {:role "user" :content prompt}]
                  :temperature 0.3})
      :message :content))

(defn- tool-message
  "Build the tool-result message for one tool call requested by the model.
   Kimi's builtin $web_search runs server-side: we just echo its arguments."
  [tool-call]
  (let [tool-call-name (-> tool-call :function :name)]
    {:role "tool"
     :tool_call_id (:id tool-call)
     :name tool-call-name
     :content (if (= tool-call-name "$web_search")
                (-> tool-call :function :arguments)
                (json/write-str (str "Error: unable to find tool by name '" tool-call-name "'")))}))

(def ^:private max-tool-rounds 10)

(defn search
  "Performs a Kimi 2 completion with web search and returns the reply text.
   Throws ExceptionInfo on errors."
  [user-question]
  (loop [messages [{:role "system" :content "You are Kimi an AI assistant who returns all answers in English."}
                   {:role "user" :content user-question}]
         round 0]
    (when (>= round max-tool-rounds)
      (throw (ex-info "Too many tool-call rounds" {:rounds round})))
    (let [choice (post-chat {:model moonshot-model
                             :messages messages
                             :temperature 0.3
                             :tools [{:type "builtin_function"
                                      :function {:name "$web_search"}}]})]
      (if (= (:finish_reason choice) "tool_calls")
        (let [assistant-message (:message choice)]
          (recur (into messages
                       (cons assistant-message
                             (map tool-message (:tool_calls assistant-message))))
                 (inc round)))
        (-> choice :message :content)))))
